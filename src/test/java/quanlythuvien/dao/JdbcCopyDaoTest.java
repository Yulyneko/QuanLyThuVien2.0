package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.OptionRef;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * JDBC wiring tests: statement binding, row mapping and exception wrapping,
 * without a database.
 */
@DisplayName("JdbcCopyDao - copy and slot statements")
class JdbcCopyDaoTest {

    private static final String DOCUMENT_ID = "DOC1";
    private static final String BARCODE = "BC-100";
    private static final String SLOT_ID = "SL1";

    private FakeJdbc connection;
    private FakeJdbc statement;
    private FakeJdbc resultSet;
    private JdbcCopyDao dao;

    @BeforeEach
    void setUp() {
        connection = FakeJdbc.create();
        statement = FakeJdbc.create();
        resultSet = FakeJdbc.create();
        connection.on("prepareStatement", args -> statement.proxy(PreparedStatement.class));
        statement.on("executeQuery", args -> resultSet.proxy(ResultSet.class));
        dao = new JdbcCopyDao(() -> connection.proxy(Connection.class));
    }

    @Test
    @DisplayName("addCopy inserts bound values and returns a generated id")
    void addCopy_BindsValuesAndReturnsId() throws Exception {
        statement.sequence("executeUpdate", 1);

        String copyId = dao.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID);

        assertThat(copyId).startsWith("CPY").hasSize(11);
        assertThat(statement.calls("setString").get(0)).containsExactly(1, copyId);
        assertThat(statement.calls("setString").get(1)).containsExactly(2, BARCODE);
        assertThat(statement.calls("setString").get(2)).containsExactly(3, DOCUMENT_ID);
        assertThat(statement.calls("setString").get(3)).containsExactly(4, SLOT_ID);
        assertThat(statement.count("executeUpdate")).isEqualTo(1);
    }

    @Test
    @DisplayName("duplicate barcode surfaces as DataAccessException with SQL cause")
    void addCopy_OnDuplicate_ThrowsDataAccessException() {
        SQLException duplicate = new SQLIntegrityConstraintViolationException(
                "Duplicate entry 'BC-100' for key 'uq_copy_barcode'");
        statement.failWith("executeUpdate", duplicate);

        assertThatThrownBy(() -> dao.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID))
                .isInstanceOf(DataAccessException.class)
                .hasCause(duplicate);
    }

    @Test
    @DisplayName("countActiveInSlot excludes discarded copies")
    void countActiveInSlot_ExcludesDiscarded() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.result("getInt", 3);

        assertThat(dao.countActiveInSlot(SLOT_ID)).isEqualTo(3);
        assertThat(statement.calls("setString").get(0)).containsExactly(1, SLOT_ID);
        assertThat(statement.calls("setString").get(1)).containsExactly(2, "DISCARDED");
    }

    @Test
    @DisplayName("countActiveInSlot returns 0 when the query has no row")
    void countActiveInSlot_WithoutRow_ReturnsZero() throws Exception {
        resultSet.sequence("next", false);

        assertThat(dao.countActiveInSlot(SLOT_ID)).isZero();
    }

    @Test
    @DisplayName("capacityOf returns the slot capacity")
    void capacityOf_WithSlot_ReturnsCapacity() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.result("getInt", 50);

        assertThat(dao.capacityOf(SLOT_ID)).hasValue(50);
    }

    @Test
    @DisplayName("capacityOf is empty for an unknown slot")
    void capacityOf_WithUnknownSlot_ReturnsEmpty() throws Exception {
        resultSet.sequence("next", false);

        assertThat(dao.capacityOf("SL404")).isEmpty();
    }

    @Test
    @DisplayName("slots maps id and label")
    void slots_MapsRows() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.on("getString", args -> "id".equals(args[0]) ? SLOT_ID : "SL1 - Kệ A");

        List<OptionRef> slots = dao.slots();

        assertThat(slots).containsExactly(new OptionRef(SLOT_ID, "SL1 - Kệ A"));
    }

    @Test
    @DisplayName("SQL failures are wrapped for count, capacity and slots")
    void readFailures_AreWrapped() {
        connection.failWith("prepareStatement", new SQLException("boom"));

        assertThatThrownBy(() -> dao.countActiveInSlot(SLOT_ID))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> dao.capacityOf(SLOT_ID))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(dao::slots)
                .isInstanceOf(DataAccessException.class);
    }
}
