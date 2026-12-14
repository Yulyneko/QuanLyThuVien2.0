package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.AuditEntry;
import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.FineType;
import quanlythuvien.model.Role;
import quanlythuvien.service.LibraryException;

import java.math.BigDecimal;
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
 * JDBC wiring for the fine statements and the audit insert.
 */
@DisplayName("JdbcFineDao - phat, thu, mien va audit")
class JdbcFineDaoTest {

    private static final String LOAN_ID = "L00000001";
    private static final String FINE_ID = "F00000001";
    private static final String LIBRARIAN = "LIB1";
    private static final LocalDate PAYMENT_DATE = LocalDate.of(2026, 12, 6);
    private static final LocalDateTime WAIVED_AT = LocalDateTime.of(2026, 12, 6, 12, 0);

    private FakeJdbc connection;
    private FakeJdbc statement;
    private FakeJdbc resultSet;
    private JdbcFineDao dao;

    @BeforeEach
    void setUp() {
        connection = FakeJdbc.create();
        statement = FakeJdbc.create();
        resultSet = FakeJdbc.create();
        connection.on("prepareStatement", args -> statement.proxy(PreparedStatement.class));
        statement.on("executeQuery", args -> resultSet.proxy(ResultSet.class));
        dao = new JdbcFineDao(() -> connection.proxy(Connection.class));
    }

    @Test
    @DisplayName("insert ghi du cot va sinh id bat dau bang F")
    void insert_BindsFineRowAndGeneratesId() throws Exception {
        FineDao.FineInsert fine = new FineDao.FineInsert(LOAN_ID, FineType.DAMAGE,
                DamageLevel.HEAVY, new BigDecimal("10000.00"), 0, new BigDecimal("5000.00"));

        String fineId = dao.insert(connection.proxy(Connection.class), fine);

        assertThat(fineId).startsWith("F");
        assertThat(preparedSql()).containsExactly(
                "INSERT INTO fine_record (id, loan_id, fine_type, damage_level, base_price, "
                        + "days_late, amount) VALUES (?, ?, ?, ?, ?, ?, ?)");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, fineId);
        assertThat(statement.calls("setString").get(1)).containsExactly(2, LOAN_ID);
        assertThat(statement.calls("setString").get(2)).containsExactly(3, "DAMAGE");
        assertThat(statement.calls("setString").get(3)).containsExactly(4, "HEAVY");
        assertThat(statement.calls("setBigDecimal").get(0))
                .containsExactly(5, new BigDecimal("10000.00"));
        assertThat(statement.calls("setInt").get(0)).containsExactly(6, 0);
        assertThat(statement.calls("setBigDecimal").get(1))
                .containsExactly(7, new BigDecimal("5000.00"));
    }

    @Test
    @DisplayName("exists dem phieu phat cung loai tren phieu muon")
    void exists_BindsLoanAndType() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.result("getLong", 1L);

        assertThat(dao.exists(connection.proxy(Connection.class), LOAN_ID, FineType.OVERDUE))
                .isTrue();
        assertThat(preparedSql()).containsExactly(
                "SELECT COUNT(*) FROM fine_record WHERE loan_id = ? AND fine_type = ?");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, LOAN_ID);
        assertThat(statement.calls("setString").get(1)).containsExactly(2, "OVERDUE");
    }

    @Test
    @DisplayName("markPaid ghi ngay thu theo dong ho va nguoi thu")
    void markPaid_BindsDateAndCollector() throws Exception {
        dao.markPaid(connection.proxy(Connection.class), FINE_ID, PAYMENT_DATE, LIBRARIAN);

        assertThat(preparedSql()).containsExactly(
                "UPDATE fine_record SET paid = TRUE, payment_date = ?, collected_by = ? WHERE id = ?");
        assertThat(statement.calls("setObject").get(0)).containsExactly(1, PAYMENT_DATE);
        assertThat(statement.calls("setString").get(0)).containsExactly(2, LIBRARIAN);
        assertThat(statement.calls("setString").get(1)).containsExactly(3, FINE_ID);
    }

    @Test
    @DisplayName("markWaived ghi ly do, nguoi mien va thoi diem")
    void markWaived_BindsReasonAndAdmin() throws Exception {
        dao.markWaived(connection.proxy(Connection.class), FINE_ID, "Mất thẻ", "ADM1", WAIVED_AT);

        assertThat(preparedSql()).containsExactly(
                "UPDATE fine_record SET waived_reason = ?, waived_by = ?, waived_at = ? WHERE id = ?");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, "Mất thẻ");
        assertThat(statement.calls("setString").get(1)).containsExactly(2, "ADM1");
        assertThat(statement.calls("setObject").get(0)).containsExactly(3, WAIVED_AT);
        assertThat(statement.calls("setString").get(2)).containsExactly(4, FINE_ID);
    }

    @Test
    @DisplayName("lockFine khoa dong phat va doc trang thai")
    void lockFine_LocksRow() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.result("getString", FINE_ID);
        resultSet.result("getBoolean", false);

        Optional<FineDao.FineRow> locked =
                dao.lockFine(connection.proxy(Connection.class), FINE_ID);

        assertThat(locked).isPresent();
        assertThat(locked.get().paid()).isFalse();
        assertThat(preparedSql()).containsExactly(
                "SELECT id, loan_id, paid, waived_by FROM fine_record WHERE id = ? FOR UPDATE");
    }

    @Test
    @DisplayName("actorRole doc vai tro tu person, khong tin route")
    void actorRole_ReadsStoredRole() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.result("getString", "ADMIN");

        assertThat(dao.actorRole(connection.proxy(Connection.class), "ADM1"))
                .contains(Role.ADMIN);
        assertThat(preparedSql()).containsExactly("SELECT `role` FROM person WHERE id = ?");
    }

    @Test
    @DisplayName("audit ghi du sau cot qua placeholder")
    void audit_InsertsAllColumns() throws Exception {
        AuditEntry entry = new AuditEntry("ADM1", "FINE_WAIVED", "fine_record", FINE_ID,
                "paid=false", "paid=false; reason=Mất thẻ");

        new JdbcAuditDao().insert(connection.proxy(Connection.class), entry);

        assertThat(preparedSql()).containsExactly(
                "INSERT INTO audit_log (actor_id, action, entity_type, entity_id, old_value, "
                        + "new_value) VALUES (?, ?, ?, ?, ?, ?)");
        assertThat(statement.calls("setString")).hasSize(6);
        assertThat(statement.calls("setString").get(1)).containsExactly(2, "FINE_WAIVED");
        assertThat(statement.calls("setString").get(5))
                .containsExactly(6, "paid=false; reason=Mất thẻ");
    }

    @Test
    @DisplayName("lockLoan khoa dong loan bang FOR UPDATE")
    void lockLoan_UsesRowLock() throws Exception {
        resultSet.sequence("next", true, false);

        dao.lockLoan(connection.proxy(Connection.class), LOAN_ID);

        assertThat(preparedSql()).containsExactly("SELECT id FROM loan WHERE id = ? FOR UPDATE");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, LOAN_ID);
    }

    @Test
    @DisplayName("lockLoan bao loi nghiep vu khi khong tim thay phieu muon")
    void lockLoan_MissingLoan_Rejected() throws Exception {
        resultSet.sequence("next", false);

        assertThatThrownBy(() -> dao.lockLoan(connection.proxy(Connection.class), LOAN_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Không tìm thấy phiếu mượn");
    }

    @Test
    @DisplayName("restoreTriggers bat lai co trigger tren connection")
    void restoreTriggers_RestoresFlag() throws Exception {
        dao.restoreTriggers(connection.proxy(Connection.class));

        assertThat(preparedSql()).containsExactly("SET @skip_loan_triggers = 0");
    }

    @Test
    @DisplayName("restoreTriggers dong connection khi khong bat lai duoc trigger")
    void restoreTriggers_WhenRestoreFails_AbortsConnection() {
        connection.failWith("prepareStatement", new SQLException("connection is gone"));

        dao.restoreTriggers(connection.proxy(Connection.class));

        assertThat(connection.count("abort")).isEqualTo(1);
    }

    @Test
    @DisplayName("suppressTriggers tat trigger audit tren connection giao dich")
    void suppressTriggers_SetsSessionFlag() throws Exception {
        dao.suppressTriggers(connection.proxy(Connection.class));

        assertThat(preparedSql()).containsExactly("SET @skip_loan_triggers = 1");
    }

    @Test
    @DisplayName("commit mot lan va tra auto-commit")
    void inTransaction_Commits() {
        String result = dao.inTransaction(work -> "ok");

        assertThat(result).isEqualTo("ok");
        assertThat(connection.count("commit")).isEqualTo(1);
        assertThat(connection.calls("setAutoCommit").get(1)).containsExactly(true);
    }

    @Test
    @DisplayName("loi SQL thi rollback va van tra auto-commit")
    void inTransaction_OnSqlFailure_RollsBack() {
        SQLException failure = new SQLException("boom");

        assertThatThrownBy(() -> dao.inTransaction(work -> {
            throw failure;
        }))
                .isInstanceOf(DataAccessException.class)
                .hasCause(failure);

        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.calls("setAutoCommit").get(1)).containsExactly(true);
    }

    @Test
    @DisplayName("loi nghiep vu thi rollback va nem lai nguyen ven")
    void inTransaction_OnRuntimeFailure_RollsBack() {
        LibraryException rejection = new LibraryException("Phiếu phạt đã được thu");

        assertThatThrownBy(() -> dao.inTransaction(work -> {
            throw rejection;
        })).isSameAs(rejection);

        assertThat(connection.count("rollback")).isEqualTo(1);
    }

    private List<String> preparedSql() {
        return connection.calls("prepareStatement").stream()
                .map(arguments -> (String) arguments[0])
                .toList();
    }
}
