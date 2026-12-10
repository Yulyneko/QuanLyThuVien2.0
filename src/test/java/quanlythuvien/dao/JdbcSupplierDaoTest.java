package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.OptionRef;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * JDBC wiring of the supplier dropdown.
 */
@DisplayName("JdbcSupplierDao - danh sach nha cung cap")
class JdbcSupplierDaoTest {

    private FakeJdbc connection;
    private FakeJdbc statement;
    private FakeJdbc resultSet;
    private JdbcSupplierDao dao;

    @BeforeEach
    void setUp() {
        connection = FakeJdbc.create();
        statement = FakeJdbc.create();
        resultSet = FakeJdbc.create();
        connection.on("prepareStatement", args -> statement.proxy(PreparedStatement.class));
        statement.on("executeQuery", args -> resultSet.proxy(ResultSet.class));
        dao = new JdbcSupplierDao(() -> connection.proxy(Connection.class));
    }

    @Test
    @DisplayName("options doc id va ten theo thu tu")
    void options_ReadsSuppliers() {
        resultSet.sequence("next", true, true, false);
        resultSet.on("getString", args -> "id".equals(args[0]) ? "SUP1" : "Nhà sách Trẻ");

        List<OptionRef> options = dao.options();

        assertThat(options).hasSize(2);
        assertThat(options.get(0).id()).isEqualTo("SUP1");
        assertThat(options.get(0).label()).isEqualTo("Nhà sách Trẻ");
        assertThat(connection.calls("prepareStatement").get(0)[0])
                .isEqualTo("SELECT id, name FROM supplier ORDER BY name, id");
    }
}
