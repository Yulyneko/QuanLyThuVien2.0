package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.CategoryRef;
import quanlythuvien.model.OptionRef;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * JDBC wiring tests for the small lookup DAOs.
 */
@DisplayName("Jdbc lookup DAOs - option mapping")
class JdbcLookupDaoTest {

    private FakeJdbc connection;
    private FakeJdbc statement;
    private FakeJdbc resultSet;

    @BeforeEach
    void setUp() {
        connection = FakeJdbc.create();
        statement = FakeJdbc.create();
        resultSet = FakeJdbc.create();
        connection.on("prepareStatement", args -> statement.proxy(PreparedStatement.class));
        statement.on("executeQuery", args -> resultSet.proxy(ResultSet.class));
    }

    @Test
    @DisplayName("categories are mapped in query order")
    void categories_MapRows() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.sequence("getString", "CNTT", "Công nghệ thông tin");

        List<CategoryRef> categories = new JdbcCategoryDao(provider()).findAll();

        assertThat(categories).containsExactly(new CategoryRef("CNTT", "Công nghệ thông tin"));
    }

    @Test
    @DisplayName("publishers and loan policies are mapped in query order")
    void referenceLists_MapRows() throws Exception {
        resultSet.sequence("next", true, false, true, false);
        resultSet.sequence("getString", "P1", "NXB Giáo dục", "LP1", "Sinh viên");
        JdbcReferenceDao dao = new JdbcReferenceDao(provider());

        assertThat(dao.publishers()).containsExactly(new OptionRef("P1", "NXB Giáo dục"));
        assertThat(dao.loanPolicies()).containsExactly(new OptionRef("LP1", "Sinh viên"));
    }

    @Test
    @DisplayName("authors are mapped in query order")
    void authors_MapRows() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.sequence("getString", "AU001", "Nguyễn Nhật Ánh");

        assertThat(new JdbcReferenceDao(provider()).authors())
                .containsExactly(new OptionRef("AU001", "Nguyễn Nhật Ánh"));
    }

    @Test
    @DisplayName("SQL failures are wrapped")
    void lookupFailures_AreWrapped() {
        connection.failWith("prepareStatement", new SQLException("boom"));

        assertThatThrownBy(() -> new JdbcCategoryDao(provider()).findAll())
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> new JdbcReferenceDao(provider()).publishers())
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> new JdbcReferenceDao(provider()).loanPolicies())
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> new JdbcReferenceDao(provider()).authors())
                .isInstanceOf(DataAccessException.class);
    }

    private ConnectionProvider provider() {
        return () -> connection.proxy(Connection.class);
    }
}
