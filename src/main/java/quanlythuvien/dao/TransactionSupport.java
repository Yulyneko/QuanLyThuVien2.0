package quanlythuvien.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Rollback, auto-commit and deadlock-retry helpers shared by the JDBC
 * transaction runners.
 */
final class TransactionSupport {

    private static final Logger LOG = LoggerFactory.getLogger(TransactionSupport.class);

    private static final int MAX_RETRIES = 3;
    private static final int MAX_CAUSE_DEPTH = 16;
    private static final String DEADLOCK_STATE = "40001";
    private static final int DEADLOCK_ERROR_CODE = 1213;

    private TransactionSupport() {
    }

    /**
     * Runs work in a transaction and retries it from scratch when InnoDB rolls
     * it back as a deadlock victim (SQLSTATE {@code 40001} or error 1213).
     *
     * @param connectionProvider source of pooled connections
     * @param failureMessage     message attached when the transaction fails
     * @param work               statements to run
     * @param <T>                result type
     * @return the work result after commit
     */
    static <T> T inTransaction(ConnectionProvider connectionProvider, String failureMessage,
                               SqlWork<T> work) {
        return inTransaction(connectionProvider, failureMessage, work, connection -> {
            // No session state to clear for this transaction runner.
        });
    }

    /**
     * Same as {@link #inTransaction(ConnectionProvider, String, SqlWork)} with a
     * cleanup hook run on the connection before auto-commit is restored.
     *
     * @param connectionProvider source of pooled connections
     * @param failureMessage     message attached when the transaction fails
     * @param work               statements to run
     * @param cleanup            session cleanup run after each attempt
     * @param <T>                result type
     * @return the work result after commit
     */
    static <T> T inTransaction(ConnectionProvider connectionProvider, String failureMessage,
                               SqlWork<T> work, Consumer<Connection> cleanup) {
        Objects.requireNonNull(connectionProvider, "connectionProvider");
        Objects.requireNonNull(work, "work");
        Objects.requireNonNull(cleanup, "cleanup");
        int attempt = 0;
        while (true) {
            attempt++;
            try {
                return once(connectionProvider, failureMessage, work, cleanup);
            } catch (DataAccessException failure) {
                if (attempt > MAX_RETRIES || !isDeadlock(failure)) {
                    throw failure;
                }
                LOG.warn("Transaction attempt {} lost a deadlock; retrying", attempt);
            }
        }
    }

    /**
     * Tells whether a failure came from a database deadlock victim.
     *
     * @param failure failure raised by a transaction
     * @return true for SQLSTATE {@code 40001} or MySQL error 1213
     */
    static boolean isDeadlock(Throwable failure) {
        Throwable current = failure;
        for (int depth = 0; current != null && depth < MAX_CAUSE_DEPTH; depth++) {
            if (current instanceof SQLException sql && deadlockIn(sql)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private static boolean deadlockIn(SQLException failure) {
        SQLException current = failure;
        while (current != null) {
            if (DEADLOCK_STATE.equals(current.getSQLState())
                    || current.getErrorCode() == DEADLOCK_ERROR_CODE) {
                return true;
            }
            current = current.getNextException();
        }
        return false;
    }

    private static <T> T once(ConnectionProvider connectionProvider, String failureMessage,
                              SqlWork<T> work, Consumer<Connection> cleanup) {
        try (Connection connection = connectionProvider.getConnection()) {
            boolean committed = false;
            boolean rolledBack = false;
            try {
                connection.setAutoCommit(false);
                try {
                    T result = work.run(connection);
                    connection.commit();
                    committed = true;
                    return result;
                } catch (SQLException e) {
                    rollback(connection, e);
                    rolledBack = true;
                    throw new DataAccessException(failureMessage, e);
                } catch (RuntimeException e) {
                    rollback(connection, e);
                    rolledBack = true;
                    throw e;
                }
            } finally {
                if (!committed && !rolledBack) {
                    rollbackQuietly(connection);
                }
                try {
                    cleanup.accept(connection);
                } finally {
                    resetAutoCommit(connection);
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException(failureMessage, e);
        }
    }

    /**
     * Rolls back and attaches any rollback failure to the original error.
     *
     * @param connection connection to roll back
     * @param failure    original failure
     */
    static void rollback(Connection connection, Throwable failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
            LOG.warn("Rollback failed during a transaction", rollbackFailure);
        }
    }

    /**
     * Rolls back, logging without replacing the original failure.
     *
     * @param connection connection to roll back
     */
    static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException e) {
            LOG.warn("Could not roll back an unfinished transaction", e);
        }
    }

    /**
     * Restores auto-commit so the pooled connection is reusable.
     *
     * @param connection connection to reset
     */
    static void resetAutoCommit(Connection connection) {
        try {
            connection.setAutoCommit(true);
        } catch (SQLException e) {
            LOG.warn("Could not restore auto-commit after a transaction", e);
        }
    }

    /**
     * Work unit running inside one transaction attempt.
     *
     * @param <T> result type
     */
    @FunctionalInterface
    interface SqlWork<T> {

        /**
         * Runs the statements.
         *
         * @param connection transaction connection
         * @return result
         * @throws SQLException when a statement fails
         */
        T run(Connection connection) throws SQLException;
    }
}
