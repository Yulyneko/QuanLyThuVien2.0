package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.OptionRef;
import quanlythuvien.model.Supplier;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * JDBC wiring of supplier reads and writes.
 */
@DisplayName("JdbcSupplierDao - nha cung cap")
class JdbcSupplierDaoTest {

    private static final Map<String, String> SUPPLIER_ROW = Map.of(
            "id", "SUP1",
            "name", "Nhà sách Trẻ",
            "contact", "0901",
            "address", "Hà Nội",
            "email", "sales@tre.vn");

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
        statement.on("executeUpdate", args -> 1);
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

    @Test
    @DisplayName("findAll doc du bo truong")
    void findAll_ReadsAllColumns() {
        resultSet.sequence("next", true, true, false);
        resultSet.on("getString", args -> SUPPLIER_ROW.get((String) args[0]));

        List<Supplier> suppliers = dao.findAll();

        assertThat(suppliers).containsExactly(
                new Supplier("SUP1", "Nhà sách Trẻ", "0901", "Hà Nội", "sales@tre.vn"),
                new Supplier("SUP1", "Nhà sách Trẻ", "0901", "Hà Nội", "sales@tre.vn"));
        assertThat(connection.calls("prepareStatement").get(0)[0])
                .isEqualTo("SELECT id, name, contact, address, email FROM supplier ORDER BY name, id");
    }

    @Test
    @DisplayName("findById bind id va tra ve supplier")
    void findById_Found_ReturnsSupplier() {
        resultSet.sequence("next", true, false);
        resultSet.on("getString", args -> SUPPLIER_ROW.get((String) args[0]));

        Optional<Supplier> found = dao.findById("SUP1");

        assertThat(found).contains(
                new Supplier("SUP1", "Nhà sách Trẻ", "0901", "Hà Nội", "sales@tre.vn"));
        assertThat(statement.calls("setString").get(0)).containsExactly(1, "SUP1");
    }

    @Test
    @DisplayName("findById khong co dong tra ve Optional.empty")
    void findById_Missing_ReturnsEmpty() {
        resultSet.sequence("next", false);

        Optional<Supplier> found = dao.findById("SUP404");

        assertThat(found).isEmpty();
    }

    @Test
    @DisplayName("insert sinh id SUP va bind du nam truong")
    void insert_GeneratesIdAndBindsFields() {
        Supplier input = new Supplier(null, "Nhà sách Trẻ", "0901", "Hà Nội", "sales@tre.vn");

        String id = dao.insert(input);

        assertThat(id).startsWith("SUP");
        assertThat(connection.calls("prepareStatement").get(0)[0]).isEqualTo(
                "INSERT INTO supplier (id, name, contact, address, email) VALUES (?, ?, ?, ?, ?)");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, id);
        assertThat(statement.calls("setString").get(1)).containsExactly(2, "Nhà sách Trẻ");
        assertThat(statement.calls("setString").get(2)).containsExactly(3, "0901");
        assertThat(statement.calls("setString").get(3)).containsExactly(4, "Hà Nội");
        assertThat(statement.calls("setString").get(4)).containsExactly(5, "sales@tre.vn");
        assertThat(statement.count("executeUpdate")).isEqualTo(1);
    }

    @Test
    @DisplayName("update bind nam truong va giu id cuoi cung")
    void update_BindsFieldsAndId() {
        Supplier input = new Supplier("SUP1", "Tên mới", "0911", "Đà Nẵng", "new@tre.vn");

        dao.update(input);

        assertThat(connection.calls("prepareStatement").get(0)[0]).isEqualTo(
                "UPDATE supplier SET name = ?, contact = ?, address = ?, email = ? WHERE id = ?");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, "Tên mới");
        assertThat(statement.calls("setString").get(4)).containsExactly(5, "SUP1");
        assertThat(statement.count("executeUpdate")).isEqualTo(1);
    }

    @Test
    @DisplayName("delete bind id va goi executeUpdate")
    void delete_BindsId() {
        dao.delete("SUP1");

        assertThat(connection.calls("prepareStatement").get(0)[0])
                .isEqualTo("DELETE FROM supplier WHERE id = ?");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, "SUP1");
        assertThat(statement.count("executeUpdate")).isEqualTo(1);
    }

    @Test
    @DisplayName("countOrders dem don mua theo supplier_id")
    void countOrders_ReturnsCount() {
        resultSet.sequence("next", true, false);
        resultSet.on("getInt", args -> 3);

        int count = dao.countOrders("SUP1");

        assertThat(count).isEqualTo(3);
        assertThat(connection.calls("prepareStatement").get(0)[0])
                .isEqualTo("SELECT COUNT(*) FROM purchase_order WHERE supplier_id = ?");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, "SUP1");
    }
}
