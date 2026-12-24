package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.CopyStatus;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.Role;
import quanlythuvien.error.LibraryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * JDBC wiring tests for the checkout transaction boundary and the row locks.
 */
@DisplayName("JdbcLoanDao - transaction boundary, reader lock and return timestamp")
class JdbcLoanDaoTest {

    private static final String READER_ID = "PSN1";
    private static final String LOAN_ID = "L00000001";
    private static final String COPY_ID = "CPY1";
    private static final String LIBRARIAN = "LIB1";
    private static final LocalDateTime REQUESTED_AT = LocalDateTime.of(2026, 12, 6, 12, 0);
    private static final LocalDate LOCAL_DATE = LocalDate.of(2026, 12, 6);
    private static final LocalDateTime INSPECTED_AT = LocalDateTime.of(2026, 12, 6, 12, 0);

    private FakeJdbc connection;
    private FakeJdbc statement;
    private FakeJdbc resultSet;
    private JdbcLoanDao dao;

    @BeforeEach
    void setUp() {
        connection = FakeJdbc.create();
        statement = FakeJdbc.create();
        resultSet = FakeJdbc.create();
        connection.on("prepareStatement", args -> statement.proxy(PreparedStatement.class));
        statement.on("executeQuery", args -> resultSet.proxy(ResultSet.class));
        dao = new JdbcLoanDao(() -> connection.proxy(Connection.class),
                new JdbcReservationDao(() -> connection.proxy(Connection.class)));
    }

    @Test
    @DisplayName("committing work commits once and restores auto-commit")
    void inTransaction_CommitsAndRestoresAutoCommit() {
        String result = dao.inTransaction(work -> "ok");

        assertThat(result).isEqualTo("ok");
        assertThat(connection.calls("setAutoCommit")).hasSize(2);
        assertThat(connection.calls("setAutoCommit").get(0)).containsExactly(false);
        assertThat(connection.calls("setAutoCommit").get(1)).containsExactly(true);
        assertThat(connection.count("commit")).isEqualTo(1);
        assertThat(connection.count("rollback")).isZero();
    }

    @Test
    @DisplayName("a SQL failure rolls back and still restores auto-commit")
    void inTransaction_OnSqlFailure_RollsBackAndRestoresAutoCommit() {
        SQLException failure = new SQLException("boom");

        assertThatThrownBy(() -> dao.inTransaction(work -> {
            throw failure;
        }))
                .isInstanceOf(DataAccessException.class)
                .hasCause(failure);

        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.count("commit")).isZero();
        assertThat(connection.calls("setAutoCommit").get(1)).containsExactly(true);
    }

    @Test
    @DisplayName("a failing commit rolls back and still restores auto-commit")
    void inTransaction_WhenCommitFails_RollsBackAndRestoresAutoCommit() {
        SQLException failure = new SQLException("commit boom");
        connection.failWith("commit", failure);

        assertThatThrownBy(() -> dao.inTransaction(work -> "ok"))
                .isInstanceOf(DataAccessException.class)
                .hasCause(failure);

        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.calls("setAutoCommit").get(1)).containsExactly(true);
    }

    @Test
    @DisplayName("a service rejection rolls back and is rethrown unchanged")
    void inTransaction_OnRuntimeFailure_RollsBackAndRethrows() {
        LibraryException rejection = new LibraryException("Phiếu mượn không hợp lệ");

        assertThatThrownBy(() -> dao.inTransaction(work -> {
            throw rejection;
        })).isSameAs(rejection);

        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.count("commit")).isZero();
        assertThat(connection.calls("setAutoCommit").get(1)).containsExactly(true);
    }

    @Test
    @DisplayName("lockReader locks reader_detail by person id")
    void lockReader_LocksReaderDetailRow() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.result("getString", READER_ID);

        Optional<String> locked = dao.lockReader(connection.proxy(Connection.class), READER_ID);

        assertThat(locked).contains(READER_ID);
        assertThat(preparedSql()).containsExactly(
                "SELECT person_id FROM reader_detail WHERE person_id = ? FOR UPDATE");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, READER_ID);
    }

    @Test
    @DisplayName("lockReader returns empty when the reader has no detail row")
    void lockReader_WithoutRow_ReturnsEmpty() throws Exception {
        resultSet.sequence("next", false);

        assertThat(dao.lockReader(connection.proxy(Connection.class), READER_ID)).isEmpty();
    }

    @Test
    @DisplayName("markPendingInspection writes the caller's return request time")
    void markPendingInspection_BindsRequestedAt() throws Exception {
        dao.markPendingInspection(connection.proxy(Connection.class), LOAN_ID, REQUESTED_AT);

        assertThat(preparedSql()).containsExactly(
                "UPDATE loan SET status = 'PENDING_INSPECTION', return_requested_at = ? WHERE id = ?");
        assertThat(statement.calls("setObject").get(0)).containsExactly(1, REQUESTED_AT);
        assertThat(statement.calls("setString").get(0)).containsExactly(2, LOAN_ID);
    }

    @Test
    @DisplayName("hoan tat hau kiem: hong hoi phiếu RETURNED, ban sao DAMAGED")
    void completeInspection_DamagedCopy_ClosesLoanAsReturned() throws Exception {
        dao.completeInspection(connection.proxy(Connection.class), new LoanDao.Inspection(
                LOAN_ID, COPY_ID, CopyStatus.DAMAGED, LIBRARIAN, LOCAL_DATE, INSPECTED_AT));

        assertThat(statement.calls("setString").get(0)).containsExactly(1, "RETURNED");
        assertThat(statement.calls("setString").get(2)).containsExactly(5, LOAN_ID);
        assertThat(statement.calls("setString").get(3)).containsExactly(1, "DAMAGED");
    }

    @Test
    @DisplayName("hoan tat hau kiem: mat sach dong phieu bang LOST")
    void completeInspection_LostCopy_ClosesLoanAsLost() throws Exception {
        dao.completeInspection(connection.proxy(Connection.class), new LoanDao.Inspection(
                LOAN_ID, COPY_ID, CopyStatus.LOST, LIBRARIAN, LOCAL_DATE, INSPECTED_AT));

        assertThat(statement.calls("setString").get(0)).containsExactly(1, "LOST");
        assertThat(statement.calls("setString").get(3)).containsExactly(1, "LOST");
    }

    @Test
    @DisplayName("lockForRenew locks the loan row with FOR UPDATE")
    void lockForRenew_UsesRowLock() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.on("getString", args -> "status".equals(args[0]) ? "BORROWED" : LOAN_ID);
        resultSet.result("getInt", 1);

        Optional<LoanDao.RenewalSnapshot> snapshot =
                dao.lockForRenew(connection.proxy(Connection.class), LOAN_ID);

        assertThat(snapshot).isPresent();
        assertThat(snapshot.get().renewCount()).isEqualTo(1);
        assertThat(preparedSql()).containsExactly(
                "SELECT l.id, l.reader_id, l.copy_id, l.due_date, l.status, l.renew_count, "
                        + "lp.loan_days, lp.max_renewals "
                        + "FROM loan l "
                        + "JOIN document_copy c ON c.id = l.copy_id "
                        + "JOIN document_item d ON d.id = c.document_id "
                        + "JOIN loan_policy lp ON lp.id = d.loan_policy_id "
                        + "WHERE l.id = ? FOR UPDATE");
    }

    @Test
    @DisplayName("extend cong them renew_count va dat han moi")
    void extend_IncrementsRenewCount() throws Exception {
        LocalDate newDue = LocalDate.of(2026, 12, 26);

        dao.extend(connection.proxy(Connection.class), LOAN_ID, newDue);

        assertThat(preparedSql()).containsExactly(
                "UPDATE loan SET due_date = ?, renew_count = renew_count + 1 WHERE id = ?");
        assertThat(statement.calls("setObject").get(0)).containsExactly(1, newDue);
        assertThat(statement.calls("setString").get(0)).containsExactly(2, LOAN_ID);
    }

    @Test
    @DisplayName("countUnpaidFines chi dem phat chua thu va chua mien")
    void countUnpaidFines_BindsReader() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.result("getLong", 2L);

        assertThat(dao.countUnpaidFines(connection.proxy(Connection.class), READER_ID))
                .isEqualTo(2L);
        assertThat(preparedSql()).containsExactly(
                "SELECT COUNT(*) FROM fine_record f JOIN loan l ON l.id = f.loan_id "
                        + "WHERE l.reader_id = ? AND f.paid = FALSE AND f.waived_by IS NULL");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, READER_ID);
    }

    @Test
    @DisplayName("countPendingReservations chi dem hold dang cho")
    void countPendingReservations_BindsDocument() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.result("getLong", 1L);

        assertThat(dao.countPendingReservations(connection.proxy(Connection.class), "DOC1"))
                .isEqualTo(1L);
        assertThat(preparedSql()).containsExactly(
                "SELECT COUNT(*) FROM reservation WHERE document_id = ? "
                        + "AND status = 'PENDING' LOCK IN SHARE MODE");
    }

    @Test
    @DisplayName("countReservedCopies chi dem ban sao dang giu cho")
    void countReservedCopies_BindsDocument() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.result("getLong", 2L);

        assertThat(dao.countReservedCopies(connection.proxy(Connection.class), "DOC1"))
                .isEqualTo(2L);
        assertThat(preparedSql()).containsExactly(
                "SELECT COUNT(*) FROM document_copy "
                        + "WHERE document_id = ? AND status = 'RESERVED' LOCK IN SHARE MODE");
    }

    @Test
    @DisplayName("documentOfCopy tra ve tai lieu cua ban sao")
    void documentOfCopy_ReturnsDocument() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.result("getString", "DOC1");

        assertThat(dao.documentOfCopy(connection.proxy(Connection.class), "CP1"))
                .contains("DOC1");
    }

    @Test
    @DisplayName("actorRole doc vai tro tu person")
    void actorRole_ReadsStoredRole() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.result("getString", "LIBRARIAN");

        assertThat(dao.actorRole(connection.proxy(Connection.class), "LIB1"))
                .contains(Role.LIBRARIAN);
        assertThat(preparedSql()).containsExactly("SELECT `role` FROM person WHERE id = ?");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, "LIB1");
    }

    @Test
    @DisplayName("page chi doc, khong ghi trang thai qua han")
    void page_DoesNotWriteOverdueStatus() throws Exception {
        dao.page(LoanStatus.BORROWED, 1, 20);

        assertThat(preparedSql()).noneMatch(sql -> sql.startsWith("UPDATE loan SET status = 'OVERDUE'"));
    }

    @Test
    @DisplayName("markOverdue chi chay khi duoc goi")
    void markOverdue_UpdatesOnlyWhenCalled() throws Exception {
        statement.result("executeUpdate", 3);

        assertThat(dao.markOverdue()).isEqualTo(3);
        assertThat(preparedSql()).containsExactly(
                "UPDATE loan SET status = 'OVERDUE' WHERE status = 'BORROWED' AND due_date < CURDATE()");
    }

    private List<String> preparedSql() {
        return connection.calls("prepareStatement").stream()
                .map(arguments -> (String) arguments[0])
                .toList();
    }
}
