package quanlythuvien.dao;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Shared transaction runner: deadlock detection, bounded retry, rollback and
 * auto-commit restoration.
 */
@DisplayName("TransactionSupport - deadlock retry, rollback and auto-commit")
class TransactionSupportTest {

    private static final String FAILED = "Không hoàn tất được giao dịch";

    @Test
    @DisplayName("retries a deadlock victim with SQLSTATE 40001 and succeeds on the next attempt")
    void inTransaction_OnDeadlockState40001_RetriesAndCommits() throws Exception {
        FakeJdbc connection = FakeJdbc.create();
        AtomicInteger commitCalls = new AtomicInteger();
        connection.on("commit", args -> {
            if (commitCalls.incrementAndGet() == 1) {
                return raise(new SQLException("Deadlock found", "40001", 1213));
            }
            return null;
        });
        AtomicInteger workCalls = new AtomicInteger();

        String result = TransactionSupport.inTransaction(provider(connection), FAILED, conn -> {
            workCalls.incrementAndGet();
            return "ok";
        });

        assertThat(result).isEqualTo("ok");
        assertThat(workCalls).hasValue(2);
        assertThat(connection.count("setAutoCommit")).isEqualTo(4);
        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.count("commit")).isEqualTo(2);
    }

    @Test
    @DisplayName("retries a deadlock reported only through MySQL error code 1213")
    void inTransaction_OnError1213_RetriesAndCommits() throws Exception {
        FakeJdbc connection = FakeJdbc.create();
        AtomicInteger workCalls = new AtomicInteger();

        String result = TransactionSupport.inTransaction(provider(connection), FAILED, conn -> {
            if (workCalls.incrementAndGet() == 1) {
                throw new SQLException("Lock wait deadlock", "HY000", 1213);
            }
            return "ok";
        });

        assertThat(result).isEqualTo("ok");
        assertThat(workCalls).hasValue(2);
        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.count("commit")).isEqualTo(1);
    }

    @Test
    @DisplayName("retries a deadlock nested inside a DataAccessException cause chain")
    void inTransaction_OnNestedDeadlock_Retries() throws Exception {
        FakeJdbc connection = FakeJdbc.create();
        AtomicInteger workCalls = new AtomicInteger();

        String result = TransactionSupport.inTransaction(provider(connection), FAILED, conn -> {
            if (workCalls.incrementAndGet() == 1) {
                throw new DataAccessException("inner", new SQLException("Deadlock", "40001"));
            }
            return "ok";
        });

        assertThat(result).isEqualTo("ok");
        assertThat(workCalls).hasValue(2);
        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.count("commit")).isEqualTo(1);
    }

    @Test
    @DisplayName("gives up after three retries and reports the wrapped SQL failure")
    void inTransaction_OnPersistentDeadlock_StopsAfterThreeRetries() {
        FakeJdbc connection = FakeJdbc.create();
        connection.failWith("commit", new SQLException("Deadlock", "40001"));
        AtomicInteger workCalls = new AtomicInteger();

        assertThatThrownBy(() -> TransactionSupport.inTransaction(provider(connection), FAILED,
                conn -> {
                    workCalls.incrementAndGet();
                    return "ok";
                }))
                .isInstanceOf(DataAccessException.class)
                .hasMessage(FAILED)
                .hasCauseInstanceOf(SQLException.class);

        assertThat(workCalls).hasValue(4);
        assertThat(connection.count("rollback")).isEqualTo(4);
        assertThat(connection.count("setAutoCommit")).isEqualTo(8);
    }

    @Test
    @DisplayName("does not retry a non-deadlock SQL failure")
    void inTransaction_OnNonDeadlockSqlFailure_DoesNotRetry() {
        FakeJdbc connection = FakeJdbc.create();
        SQLException failure = new SQLException("Lock wait timeout", "HY000", 1205);
        AtomicInteger workCalls = new AtomicInteger();

        assertThatThrownBy(() -> TransactionSupport.inTransaction(provider(connection), FAILED,
                conn -> {
                    workCalls.incrementAndGet();
                    throw failure;
                }))
                .isInstanceOf(DataAccessException.class)
                .hasCause(failure);

        assertThat(workCalls).hasValue(1);
        assertThat(connection.count("rollback")).isEqualTo(1);
    }

    @Test
    @DisplayName("runs the cleanup hook on every attempt before restoring auto-commit")
    void inTransaction_OnDeadlock_RunsCleanupOnEachAttempt() throws Exception {
        FakeJdbc connection = FakeJdbc.create();
        AtomicInteger workCalls = new AtomicInteger();
        AtomicInteger cleanupCalls = new AtomicInteger();

        String result = TransactionSupport.inTransaction(provider(connection), FAILED, conn -> {
            if (workCalls.incrementAndGet() == 1) {
                throw new SQLException("Deadlock", "40001");
            }
            return "ok";
        }, conn -> cleanupCalls.incrementAndGet());

        assertThat(result).isEqualTo("ok");
        assertThat(cleanupCalls).hasValue(2);
        assertThat(connection.count("setAutoCommit")).isEqualTo(4);
    }

    @Test
    @DisplayName("rolls back and rethrows a runtime failure unchanged")
    void inTransaction_OnRuntimeFailure_RollsBackAndRethrows() {
        FakeJdbc connection = FakeJdbc.create();
        IllegalStateException boom = new IllegalStateException("boom");

        assertThatThrownBy(() -> TransactionSupport.inTransaction(provider(connection), FAILED,
                conn -> {
                    throw boom;
                })).isSameAs(boom);

        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.count("setAutoCommit")).isEqualTo(2);
    }

    @Test
    @DisplayName("detects SQLSTATE 40001, error 1213 and a nested next exception")
    void isDeadlock_DetectsStateCodeAndNextException() {
        assertThat(TransactionSupport.isDeadlock(new SQLException("x", "40001"))).isTrue();
        assertThat(TransactionSupport.isDeadlock(new SQLException("x", "HY000", 1213))).isTrue();
        SQLException outer = new SQLException("outer", "HY000");
        outer.setNextException(new SQLException("inner", "40001"));

        assertThat(TransactionSupport.isDeadlock(outer)).isTrue();
        assertThat(TransactionSupport.isDeadlock(new SQLException("x", "45000"))).isFalse();
    }

    private static ConnectionProvider provider(FakeJdbc connection) {
        return () -> connection.proxy(Connection.class);
    }

    private static Object raise(Throwable failure) {
        TransactionSupportTest.<RuntimeException>sneakyThrow(failure);
        return null;
    }

    @SuppressWarnings("unchecked")
    private static <E extends Throwable> void sneakyThrow(Throwable failure) throws E {
        throw (E) failure;
    }
}
