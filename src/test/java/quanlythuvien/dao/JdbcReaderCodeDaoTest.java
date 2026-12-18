package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("JdbcReaderCodeDao - persistent reader code queries")
class JdbcReaderCodeDaoTest {

    private static final String READER_ID = "P001";
    private static final String CODE = "ABCD2345";
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 17);

    private FakeJdbc connection;
    private FakeJdbc statement;
    private FakeJdbc resultSet;
    private JdbcReaderCodeDao dao;

    @BeforeEach
    void setUp() {
        connection = FakeJdbc.create();
        statement = FakeJdbc.create();
        resultSet = FakeJdbc.create();
        connection.on("prepareStatement", args -> statement.proxy(PreparedStatement.class));
        statement.on("executeQuery", args -> resultSet.proxy(ResultSet.class));
        dao = new JdbcReaderCodeDao(() -> connection.proxy(Connection.class));
    }

    @Test
    @DisplayName("codeOf returns the stored code of a reader")
    void codeOf_ReturnsCode() throws Exception {
        resultSet.sequence("next", true);
        resultSet.result("getString", CODE);

        Optional<String> code = dao.codeOf(READER_ID);

        assertThat(code).contains(CODE);
        assertThat(preparedSql()).containsExactly(
                "SELECT code FROM reader_code WHERE person_id = ?");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, READER_ID);
    }

    @Test
    @DisplayName("personOf resolves a code to its reader")
    void personOf_ReturnsReader() throws Exception {
        resultSet.sequence("next", true);
        resultSet.result("getString", READER_ID);

        Optional<String> person = dao.personOf(CODE);

        assertThat(person).contains(READER_ID);
        assertThat(preparedSql()).containsExactly(
                "SELECT person_id FROM reader_code WHERE code = ?");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, CODE);
    }

    @Test
    @DisplayName("changedOn returns the date or empty when never changed")
    void changedOn_ReadsNullableDate() throws Exception {
        resultSet.sequence("next", true);
        resultSet.result("getObject", TODAY);
        assertThat(dao.changedOn(READER_ID)).contains(TODAY);
    }

    @Test
    @DisplayName("insert stores the reader's first code")
    void insert_StoresFirstCode() throws Exception {
        statement.result("executeUpdate", 1);

        assertThat(dao.insert(READER_ID, CODE)).isTrue();
        assertThat(preparedSql()).containsExactly(
                "INSERT INTO reader_code (person_id, code, changed_on) VALUES (?, ?, NULL)");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, READER_ID);
        assertThat(statement.calls("setString").get(1)).containsExactly(2, CODE);
    }

    @Test
    @DisplayName("insert returns false when the code or reader row collides")
    void insert_DuplicateReturnsFalse() throws Exception {
        statement.failWith("executeUpdate", new SQLIntegrityConstraintViolationException("dup"));

        assertThat(dao.insert(READER_ID, CODE)).isFalse();
    }

    @Test
    @DisplayName("insert wraps non-integrity failures in DataAccessException")
    void insert_SqlFailure_IsWrapped() throws Exception {
        statement.failWith("executeUpdate", new SQLException("boom"));

        assertThatThrownBy(() -> dao.insert(READER_ID, CODE))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("updateCode only replaces a code when not already changed today")
    void updateCode_GuardsDailyLimit() throws Exception {
        statement.result("executeUpdate", 1);

        assertThat(dao.updateCode(READER_ID, "EFGH6789", TODAY)).isTrue();
        assertThat(preparedSql()).containsExactly(
                "UPDATE reader_code SET code = ?, changed_on = ? "
                        + "WHERE person_id = ? AND (changed_on IS NULL OR changed_on < ?)");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, "EFGH6789");
        assertThat(statement.calls("setObject").get(0)).containsExactly(2, TODAY);
        assertThat(statement.calls("setString").get(1)).containsExactly(3, READER_ID);
        assertThat(statement.calls("setObject").get(1)).containsExactly(4, TODAY);
    }

    @Test
    @DisplayName("updateCode returns false when no row was changed")
    void updateCode_NoRowReturnsFalse() throws Exception {
        statement.result("executeUpdate", 0);

        assertThat(dao.updateCode(READER_ID, "EFGH6789", TODAY)).isFalse();
    }

    @Test
    @DisplayName("updateCode treats a taken code as false instead of failing")
    void updateCode_DuplicateReturnsFalse() throws Exception {
        statement.failWith("executeUpdate", new SQLIntegrityConstraintViolationException("dup"));

        assertThat(dao.updateCode(READER_ID, "EFGH6789", TODAY)).isFalse();
    }

    @Test
    @DisplayName("query failures are translated to DataAccessException")
    void codeOf_SqlFailure_IsWrapped() throws Exception {
        connection.failWith("prepareStatement", new SQLException("boom"));

        assertThatThrownBy(() -> dao.codeOf(READER_ID))
                .isInstanceOf(DataAccessException.class);
    }

    private List<String> preparedSql() {
        return connection.calls("prepareStatement").stream()
                .map(arguments -> (String) arguments[0])
                .toList();
    }
}
