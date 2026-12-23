package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.LoanHistory;
import quanlythuvien.model.ReaderForm;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * JDBC wiring tests for reader writes and loan queries.
 */
@DisplayName("JdbcReaderDao - reader statements and loan queries")
class JdbcReaderDaoTest {

    private static final String READER_ID = "PSN1A2B3C4D";

    private FakeJdbc connection;
    private FakeJdbc statement;
    private FakeJdbc resultSet;
    private JdbcReaderDao dao;

    @BeforeEach
    void setUp() {
        connection = FakeJdbc.create();
        statement = FakeJdbc.create();
        resultSet = FakeJdbc.create();
        connection.on("prepareStatement", args -> statement.proxy(PreparedStatement.class));
        statement.on("executeQuery", args -> resultSet.proxy(ResultSet.class));
        dao = new JdbcReaderDao(() -> connection.proxy(Connection.class));
    }

    @Test
    @DisplayName("the quota source query counts borrowed, overdue and pending-inspection loans")
    void activeLoanCount_BindsReaderAndBothOutStatuses() {
        resultSet.sequence("next", true);
        resultSet.on("getInt", args -> 3);

        int count = dao.activeLoanCount(READER_ID);

        assertThat(count).isEqualTo(3);
        assertThat(preparedSql()).anyMatch(sql ->
                sql.contains("FROM loan WHERE reader_id = ? AND status IN (?, ?, ?)"));
        assertThat(statement.calls("setString").get(0)).containsExactly(1, READER_ID);
        assertThat(statement.calls("setString").get(1)).containsExactly(2, "BORROWED");
        assertThat(statement.calls("setString").get(2)).containsExactly(3, "OVERDUE");
        assertThat(statement.calls("setString").get(3)).containsExactly(4, "PENDING_INSPECTION");
    }

    @Test
    @DisplayName("unpaid fine count ignores paid and waived fines")
    void countUnpaidFines_BindsReader() {
        resultSet.sequence("next", true);
        resultSet.on("getLong", args -> 2L);

        long count = dao.countUnpaidFines(READER_ID);

        assertThat(count).isEqualTo(2L);
        assertThat(preparedSql()).anyMatch(sql -> sql.contains(
                "WHERE l.reader_id = ? AND f.paid = FALSE AND f.waived_by IS NULL"));
        assertThat(statement.calls("setString").get(0)).containsExactly(1, READER_ID);
    }

    @Test
    @DisplayName("locking binds active=false and the person id")
    void setActive_BindsActiveFlagAndPersonId() {
        statement.sequence("executeUpdate", 1);

        dao.setActive(READER_ID, false, null);

        assertThat(preparedSql())
                .contains("UPDATE reader_detail SET active = ? WHERE person_id = ?");
        assertThat(statement.calls("setBoolean").get(0)).containsExactly(1, false);
        assertThat(statement.calls("setString").get(0)).containsExactly(2, READER_ID);
    }

    @Test
    @DisplayName("unlocking binds active=true")
    void setActive_WithActiveTrue_BindsTrue() {
        statement.sequence("executeUpdate", 1);

        dao.setActive(READER_ID, true, null);

        assertThat(statement.calls("setBoolean").get(0)).containsExactly(1, true);
    }

    @Test
    @DisplayName("locking an unknown reader fails with the not-found message")
    void setActive_WithZeroRows_ThrowsNotFound() {
        statement.sequence("executeUpdate", 0);

        assertThatThrownBy(() -> dao.setActive("PSNKHONGCO", false, null))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("Không tìm thấy độc giả");
    }

    @Test
    @DisplayName("update sets @audit_actor so the trigger records who changed the account")
    void update_WithActor_SetsAuditActor() {
        statement.sequence("executeUpdate", 1);

        dao.update(form(READER_ID), 10, "P-LIBRARIAN");

        assertThat(preparedSql()).anyMatch(sql -> sql.equals("SET @audit_actor = ?"));
        assertThat(statement.calls("setString").get(0)).containsExactly(1, "P-LIBRARIAN");
        assertThat(preparedSql()).anyMatch(sql -> sql.equals("SET @audit_actor = NULL"));
    }

    @Test
    @DisplayName("setActive sets @audit_actor so the trigger records who locked the card")
    void setActive_WithActor_SetsAuditActor() {
        statement.sequence("executeUpdate", 1);

        dao.setActive(READER_ID, false, "P-LIBRARIAN");

        assertThat(preparedSql()).anyMatch(sql -> sql.equals("SET @audit_actor = ?"));
        assertThat(statement.calls("setString").get(0)).containsExactly(1, "P-LIBRARIAN");
        assertThat(statement.calls("setBoolean").get(0)).containsExactly(1, false);
    }
    @Test
    @DisplayName("create writes person and reader_detail in one transaction")
    void create_WritesPersonAndDetailInOneTransaction() {
        statement.sequence("executeUpdate", 1);

        String personId = dao.create(form(null), 10);

        assertThat(personId).startsWith("PSN").hasSize(11);
        assertThat(connection.calls("setAutoCommit").get(0)).containsExactly(false);
        assertThat(connection.calls("setAutoCommit").get(1)).containsExactly(true);
        assertThat(connection.count("commit")).isEqualTo(1);
        assertThat(statement.count("executeUpdate")).isEqualTo(2);
        assertThat(preparedSql().get(0)).startsWith("INSERT INTO person");
        assertThat(preparedSql().get(1)).startsWith("INSERT INTO reader_detail");
    }

    @Test
    @DisplayName("create binds the generated id, the password hash and the quota")
    void create_BindsIdPasswordAndQuota() {
        statement.sequence("executeUpdate", 1);
        ReaderForm form = form(null);
        form.setPasswordHash("pbkdf2_sha256$600000$c2FsdA==$aGFzaA==");

        String personId = dao.create(form, 10);

        assertThat(statement.calls("setString").get(0)).containsExactly(1, personId);
        assertThat(statement.calls("setString").get(2)).containsExactly(3, "READER");
        assertThat(statement.calls("setString").get(4))
                .containsExactly(5, "pbkdf2_sha256$600000$c2FsdA==$aGFzaA==");
        assertThat(statement.calls("setInt").get(0)).containsExactly(6, 10);
    }

    @Test
    @DisplayName("create never writes an empty password hash")
    void create_WithoutPasswordHash_FailsBeforeInsert() {
        ReaderForm form = form(null);
        form.setPasswordHash(null);

        assertThatThrownBy(() -> dao.create(form, 10))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("Mật khẩu chưa được mã hoá");
        assertThat(connection.count("commit")).isZero();
        assertThat(connection.count("prepareStatement")).isZero();
    }

    @Test
    @DisplayName("update without a new hash keeps the stored password_hash")
    void update_WithoutPasswordHash_LeavesPasswordAlone() {
        statement.sequence("executeUpdate", 1, 1);
        ReaderForm form = form(READER_ID);
        form.setPasswordHash(null);

        dao.update(form, 10, null);

        assertThat(preparedSql()).anyMatch(sql ->
                sql.contains("UPDATE person SET full_name") && !sql.contains("password_hash"));
    }

    @Test
    @DisplayName("update with a new hash rewrites password_hash")
    void update_WithPasswordHash_WritesPasswordHash() {
        statement.sequence("executeUpdate", 1, 1, 1);
        ReaderForm form = form(READER_ID);
        form.setPasswordHash("pbkdf2_sha256$600000$c2FsdA==$aGFzaA==");

        dao.update(form, 10, null);

        assertThat(preparedSql()).anyMatch(sql ->
                sql.contains("UPDATE person SET password_hash = ? WHERE id = ?"));
        assertThat(statement.calls("setString").stream()
                .filter(args -> args[1] instanceof String
                        && "pbkdf2_sha256$600000$c2FsdA==$aGFzaA==".equals(args[1])))
                .isNotEmpty();
    }

    @Test
    @DisplayName("a SQL failure during create rolls back")
    void create_OnSqlFailure_RollsBack() {
        statement.failWith("executeUpdate", new SQLException("boom"));

        assertThatThrownBy(() -> dao.create(form(null), 10))
                .isInstanceOf(DataAccessException.class);
        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.count("commit")).isZero();
    }

    @Test
    @DisplayName("update touches person, password_hash and reader_detail then commits")
    void update_WritesBothTablesAndCommits() {
        statement.sequence("executeUpdate", 1, 1, 1);

        dao.update(form(READER_ID), 10, null);

        assertThat(statement.count("executeUpdate")).isEqualTo(3);
        assertThat(connection.count("commit")).isEqualTo(1);
        assertThat(preparedSql()).anyMatch(sql -> sql.contains("UPDATE person SET full_name"));
        assertThat(preparedSql()).anyMatch(sql -> sql.contains("UPDATE person SET password_hash"));
        assertThat(preparedSql()).anyMatch(sql -> sql.contains("UPDATE reader_detail SET card_number"));
        assertThat(statement.calls("setInt").get(0)).containsExactly(5, 10);
    }

    @Test
    @DisplayName("updating an unknown reader rolls back and fails")
    void update_WithUnknownReader_RollsBack() {
        statement.sequence("executeUpdate", 0);

        assertThatThrownBy(() -> dao.update(form(READER_ID), 10, null))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("Không tìm thấy độc giả");
        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.count("commit")).isZero();
    }

    @Test
    @DisplayName("history orders newest first and binds size plus offset")
    void history_BindsPagingAndMapsRow() {
        resultSet.sequence("next", true, false);
        resultSet.on("getString", args -> switch ((String) args[0]) {
            case "id" -> "LOAN1";
            case "document_title" -> "Lập trình Java";
            case "status" -> "BORROWED";
            default -> null;
        });
        resultSet.on("getObject", args -> switch ((String) args[0]) {
            case "borrow_date" -> LocalDate.of(2026, 1, 1);
            case "due_date" -> LocalDate.of(2026, 1, 15);
            default -> null;
        });

        List<LoanHistory> loans = dao.history(READER_ID, 2, 10);

        assertThat(loans).hasSize(1);
        assertThat(loans.get(0).getDocumentTitle()).isEqualTo("Lập trình Java");
        assertThat(loans.get(0).getStatusLabel()).isEqualTo("Đang mượn");
        assertThat(preparedSql()).anyMatch(sql ->
                sql.contains("ORDER BY l.borrow_date DESC, l.id DESC LIMIT ? OFFSET ?"));
        assertThat(statement.calls("setString").get(0)).containsExactly(1, READER_ID);
        assertThat(statement.calls("setInt").get(0)).containsExactly(2, 10);
        assertThat(statement.calls("setLong").get(0)).containsExactly(3, 10L);
    }

    @Test
    @DisplayName("countHistory counts every loan of the reader")
    void countHistory_BindsReaderId() {
        resultSet.sequence("next", true);
        resultSet.on("getLong", args -> 5L);

        assertThat(dao.countHistory(READER_ID)).isEqualTo(5L);
        assertThat(statement.calls("setString").get(0)).containsExactly(1, READER_ID);
    }

    @Test
    @DisplayName("history wraps SQL failures")
    void history_OnSqlFailure_Wraps() {
        connection.failWith("prepareStatement", new SQLException("boom"));

        assertThatThrownBy(() -> dao.history(READER_ID, 1, 10))
                .isInstanceOf(DataAccessException.class);
    }

    private List<String> preparedSql() {
        return connection.calls("prepareStatement").stream()
                .map(arguments -> (String) arguments[0])
                .toList();
    }

    private static ReaderForm form(String personId) {
        ReaderForm form = new ReaderForm();
        form.setPersonId(personId);
        form.setUsername("sv01");
        form.setFullName("Nguyễn Văn A");
        form.setEmail("a@example.com");
        form.setPhone("0901234567");
        form.setAddress("Hà Nội");
        form.setCardNumber("CARD-001");
        form.setReaderType("STUDENT");
        form.setMembershipDate("2024-09-01");
        form.setActive(true);
        form.setPasswordHash("pbkdf2_sha256$600000$c2FsdA==$aGFzaA==");
        return form;
    }
}
