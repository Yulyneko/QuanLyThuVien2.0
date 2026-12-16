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
 * JDBC wiring tests: statement order, parameter binding, row mapping and
 * exception wrapping, without a database.
 */
@DisplayName("JdbcCopyDao - copy and slot statements")
class JdbcCopyDaoTest {

    private static final String DOCUMENT_ID = "DOC1";
    private static final String BARCODE = "BC-100";
    private static final String SLOT_ID = "SL1";
    private static final String POLICY_ID = "LP1";

    private FakeJdbc connection;
    private FakeJdbc lockStatement;
    private FakeJdbc countStatement;
    private FakeJdbc insertStatement;
    private FakeJdbc capacityStatement;
    private FakeJdbc slotPolicyStatement;
    private FakeJdbc documentPolicyStatement;
    private FakeJdbc slotsStatement;
    private FakeJdbc lockResult;
    private FakeJdbc countResult;
    private FakeJdbc capacityResult;
    private FakeJdbc slotPolicyResult;
    private FakeJdbc documentPolicyResult;
    private FakeJdbc slotsResult;
    private JdbcCopyDao dao;

    @BeforeEach
    void setUp() {
        connection = FakeJdbc.create();
        lockStatement = FakeJdbc.create();
        countStatement = FakeJdbc.create();
        insertStatement = FakeJdbc.create();
        capacityStatement = FakeJdbc.create();
        slotPolicyStatement = FakeJdbc.create();
        documentPolicyStatement = FakeJdbc.create();
        slotsStatement = FakeJdbc.create();
        lockResult = FakeJdbc.create();
        countResult = FakeJdbc.create();
        capacityResult = FakeJdbc.create();
        slotPolicyResult = FakeJdbc.create();
        documentPolicyResult = FakeJdbc.create();
        slotsResult = FakeJdbc.create();
        connection.on("prepareStatement", args -> statementFor((String) args[0]));
        lockStatement.on("executeQuery", args -> lockResult.proxy(ResultSet.class));
        countStatement.on("executeQuery", args -> countResult.proxy(ResultSet.class));
        capacityStatement.on("executeQuery", args -> capacityResult.proxy(ResultSet.class));
        slotPolicyStatement.on("executeQuery", args -> slotPolicyResult.proxy(ResultSet.class));
        documentPolicyStatement.on("executeQuery", args -> documentPolicyResult.proxy(ResultSet.class));
        slotsStatement.on("executeQuery", args -> slotsResult.proxy(ResultSet.class));
        dao = new JdbcCopyDao(() -> connection.proxy(Connection.class));
    }

    @Test
    @DisplayName("addCopy locks the slot, counts, then inserts inside one transaction")
    void addCopy_LocksSlotBeforeCountingAndInserting() {
        stubSlot(5, 2);
        insertStatement.sequence("executeUpdate", 1);

        String copyId = dao.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID);

        assertThat(copyId).startsWith("CPY").hasSize(11);
        List<String> sql = preparedSql();
        assertThat(sql).hasSize(5);
        assertThat(sql.get(0)).contains("FOR UPDATE");
        assertThat(sql.get(1)).contains("z.loan_policy_id");
        assertThat(sql.get(2)).contains("loan_policy_id FROM document_item");
        assertThat(sql.get(3)).contains("COUNT(*)");
        assertThat(sql.get(4)).contains("INSERT INTO document_copy");
        assertThat(connection.calls("setAutoCommit").get(0)).containsExactly(false);
        assertThat(connection.calls("setAutoCommit").get(1)).containsExactly(true);
        assertThat(connection.count("commit")).isEqualTo(1);
    }

    @Test
    @DisplayName("addCopy binds the barcode, document, slot and explicit AVAILABLE status")
    void addCopy_BindsExplicitAvailableStatus() {
        stubSlot(5, 2);
        insertStatement.sequence("executeUpdate", 1);

        String copyId = dao.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID);

        assertThat(insertStatement.calls("setString").get(0)).containsExactly(1, copyId);
        assertThat(insertStatement.calls("setString").get(1)).containsExactly(2, BARCODE);
        assertThat(insertStatement.calls("setString").get(2)).containsExactly(3, DOCUMENT_ID);
        assertThat(insertStatement.calls("setString").get(3)).containsExactly(4, SLOT_ID);
        assertThat(insertStatement.calls("setString").get(4)).containsExactly(5, "AVAILABLE");
    }

    @Test
    @DisplayName("addCopy on a caller connection inserts on that transaction only")
    void addCopyOnConnection_SkipsLocalTransaction() throws Exception {
        insertStatement.sequence("executeUpdate", 1);

        String copyId = dao.addCopy(connection.proxy(Connection.class), DOCUMENT_ID, BARCODE, SLOT_ID);

        assertThat(copyId).startsWith("CPY").hasSize(11);
        assertThat(preparedSql()).hasSize(1);
        assertThat(preparedSql().get(0)).contains("INSERT INTO document_copy");
        assertThat(connection.calls("setAutoCommit")).isEmpty();
        assertThat(connection.count("commit")).isZero();
        assertThat(connection.count("rollback")).isZero();
    }

    @Test
    @DisplayName("a full slot aborts with SlotFullException and never prepares the insert")
    void addCopy_WithFullSlot_AbortsWithoutInsert() {
        stubSlot(2, 2);

        assertThatThrownBy(() -> dao.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID))
                .isInstanceOf(SlotFullException.class)
                .hasMessageContaining("2 bản sao");
        assertThat(preparedSql()).noneMatch(sql -> sql.contains("INSERT INTO document_copy"));
        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.count("commit")).isZero();
    }

    @Test
    @DisplayName("a slot above capacity also aborts without insert")
    void addCopy_WithOverfullSlot_AbortsWithoutInsert() {
        stubSlot(1, 3);

        assertThatThrownBy(() -> dao.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID))
                .isInstanceOf(SlotFullException.class);
        assertThat(preparedSql()).noneMatch(sql -> sql.contains("INSERT INTO document_copy"));
        assertThat(connection.count("rollback")).isEqualTo(1);
    }

    @Test
    @DisplayName("an unknown slot aborts before the count and the insert")
    void addCopy_WithUnknownSlot_AbortsWithoutInsert() {
        lockResult.sequence("next", false);

        assertThatThrownBy(() -> dao.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID))
                .isInstanceOf(SlotMissingException.class)
                .hasMessageContaining(SLOT_ID);
        assertThat(preparedSql()).noneMatch(sql -> sql.contains("COUNT(*)"));
        assertThat(preparedSql()).noneMatch(sql -> sql.contains("INSERT INTO document_copy"));
        assertThat(connection.count("rollback")).isEqualTo(1);
    }

    @Test
    @DisplayName("a slot in a zone of another policy aborts without insert")
    void addCopy_PolicyMismatch_AbortsWithoutInsert() {
        stubSlotPolicies("LP2", POLICY_ID);
        lockResult.sequence("next", true, false);
        lockResult.result("getInt", 5);

        assertThatThrownBy(() -> dao.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID))
                .isInstanceOf(SlotPolicyMismatchException.class)
                .hasMessageContaining(SLOT_ID);
        assertThat(preparedSql()).noneMatch(sql -> sql.contains("INSERT INTO document_copy"));
        assertThat(connection.count("rollback")).isEqualTo(1);
    }

    @Test
    @DisplayName("a hold-area slot has no policy and is rejected")
    void addCopy_HoldAreaSlot_AbortsWithoutInsert() {
        stubSlotPolicies(null, POLICY_ID);
        lockResult.sequence("next", true, false);
        lockResult.result("getInt", 5);

        assertThatThrownBy(() -> dao.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID))
                .isInstanceOf(SlotPolicyMismatchException.class);
        assertThat(preparedSql()).noneMatch(sql -> sql.contains("INSERT INTO document_copy"));
    }

    @Test
    @DisplayName("a slot row whose zone is missing fails as SlotMissingException")
    void addCopy_SlotWithoutZone_ThrowsSlotMissing() {
        stubSlotPolicies("LP1", POLICY_ID);
        slotPolicyResult.sequence("next", false);
        lockResult.sequence("next", true, false);
        lockResult.result("getInt", 5);

        assertThatThrownBy(() -> dao.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID))
                .isInstanceOf(SlotMissingException.class);
    }

    @Test
    @DisplayName("duplicate barcode surfaces as DataAccessException with SQL cause and rolls back")
    void addCopy_OnDuplicate_ThrowsDataAccessException() {
        stubSlot(5, 0);
        SQLException duplicate = new SQLIntegrityConstraintViolationException(
                "Duplicate entry 'BC-100' for key 'uq_copy_barcode'");
        insertStatement.failWith("executeUpdate", duplicate);

        assertThatThrownBy(() -> dao.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID))
                .isInstanceOf(DataAccessException.class)
                .hasCause(duplicate);
        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.count("commit")).isZero();
    }

    @Test
    @DisplayName("countActiveInSlot excludes discarded copies")
    void countActiveInSlot_ExcludesDiscarded() throws Exception {
        countResult.sequence("next", true, false);
        countResult.result("getInt", 3);

        assertThat(dao.countActiveInSlot(SLOT_ID)).isEqualTo(3);
        assertThat(countStatement.calls("setString").get(0)).containsExactly(1, SLOT_ID);
        assertThat(countStatement.calls("setString").get(1)).containsExactly(2, "DISCARDED");
    }

    @Test
    @DisplayName("countActiveInSlot returns 0 when the query has no row")
    void countActiveInSlot_WithoutRow_ReturnsZero() {
        countResult.sequence("next", false);

        assertThat(dao.countActiveInSlot(SLOT_ID)).isZero();
    }

    @Test
    @DisplayName("capacityOf returns the slot capacity")
    void capacityOf_WithSlot_ReturnsCapacity() {
        capacityResult.sequence("next", true, false);
        capacityResult.result("getInt", 50);

        assertThat(dao.capacityOf(SLOT_ID)).hasValue(50);
    }

    @Test
    @DisplayName("capacityOf is empty for an unknown slot")
    void capacityOf_WithUnknownSlot_ReturnsEmpty() {
        capacityResult.sequence("next", false);

        assertThat(dao.capacityOf("SL404")).isEmpty();
    }

    @Test
    @DisplayName("slots maps id and label")
    void slots_MapsRows() {
        slotsResult.sequence("next", true, false);
        slotsResult.on("getString", args -> "id".equals(args[0]) ? SLOT_ID : "SL1 - Kệ A");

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

    private Object statementFor(String sql) {
        if (sql.contains("FOR UPDATE")) {
            return lockStatement.proxy(PreparedStatement.class);
        }
        if (sql.contains("z.loan_policy_id FROM slot")) {
            return slotPolicyStatement.proxy(PreparedStatement.class);
        }
        if (sql.contains("loan_policy_id FROM document_item")) {
            return documentPolicyStatement.proxy(PreparedStatement.class);
        }
        if (sql.contains("COUNT(*)")) {
            return countStatement.proxy(PreparedStatement.class);
        }
        if (sql.contains("INSERT INTO document_copy")) {
            return insertStatement.proxy(PreparedStatement.class);
        }
        if (sql.contains("CONCAT")) {
            return slotsStatement.proxy(PreparedStatement.class);
        }
        return capacityStatement.proxy(PreparedStatement.class);
    }

    private void stubSlot(int capacity, int used) {
        stubSlotPolicies(POLICY_ID, POLICY_ID);
        lockResult.sequence("next", true, false);
        lockResult.result("getInt", capacity);
        countResult.sequence("next", true, false);
        countResult.result("getInt", used);
    }

    private void stubSlotPolicies(String slotPolicy, String documentPolicy) {
        slotPolicyResult.sequence("next", true, false);
        slotPolicyResult.result("getString", slotPolicy);
        documentPolicyResult.sequence("next", true, false);
        documentPolicyResult.result("getString", documentPolicy);
    }

    private List<String> preparedSql() {
        return connection.calls("prepareStatement").stream()
                .map(arguments -> (String) arguments[0])
                .toList();
    }
}
