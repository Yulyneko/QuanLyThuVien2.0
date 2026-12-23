package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.PurchaseItem;
import quanlythuvien.model.PurchaseState;
import quanlythuvien.model.Role;
import quanlythuvien.service.LibraryException;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * SQL and binds of the purchase order statements.
 */
@DisplayName("JdbcPurchaseOrderDao - don mua, ngan sach, o ke va audit")
class JdbcPurchaseOrderDaoTest {

    private static final String ORDER_ID = "PO000001";
    private static final String SUPPLIER_ID = "SUP1";
    private static final String LIBRARIAN = "LIB1";
    private static final String ADMIN = "ADM1";
    private static final String DOCUMENT_ID = "DOC1";
    private static final String POLICY_ID = "LP2";
    private static final String SLOT_ID = "Z1-K01-D02-O04";
    private static final int FISCAL_YEAR = 2026;
    private static final int QUANTITY = 2;
    private static final BigDecimal UNIT_PRICE = new BigDecimal("50000.00");
    private static final BigDecimal TOTAL = new BigDecimal("100000.00");
    private static final LocalDate ORDER_DATE = LocalDate.of(2026, 12, 10);
    private static final LocalDateTime APPROVED_AT = LocalDateTime.of(2026, 12, 10, 10, 0);

    private FakeJdbc connection;
    private FakeJdbc statement;
    private FakeJdbc resultSet;
    private JdbcPurchaseOrderDao dao;
    private Map<String, Object> columns;

    @BeforeEach
    void setUp() {
        connection = FakeJdbc.create();
        statement = FakeJdbc.create();
        resultSet = FakeJdbc.create();
        columns = new HashMap<>();
        connection.on("prepareStatement", args -> statement.proxy(PreparedStatement.class));
        statement.on("executeQuery", args -> resultSet.proxy(ResultSet.class));
        statement.on("executeUpdate", args -> 1);
        resultSet.on("getString", args -> String.valueOf(columnValue(args)));
        resultSet.on("getObject", args -> columnValue(args));
        resultSet.on("getInt", args -> columnValue(args));
        resultSet.on("getBigDecimal", args -> columnValue(args));
        dao = new JdbcPurchaseOrderDao(() -> connection.proxy(Connection.class));
    }

    @Test
    @DisplayName("insertOrder ghi header DRAFT va sinh id bat dau bang PO")
    void insertOrder_BindsDraft() throws Exception {
        PurchaseOrderDao.DraftOrder draft = new PurchaseOrderDao.DraftOrder(
                SUPPLIER_ID, ORDER_DATE, TOTAL, LIBRARIAN);

        String orderId = dao.insertOrder(connection.proxy(Connection.class), draft);

        assertThat(orderId).startsWith("PO");
        assertThat(preparedSql()).containsExactly(
                "INSERT INTO purchase_order (id, supplier_id, order_date, status, total_cost, "
                        + "created_by) VALUES (?, ?, ?, 'DRAFT', ?, ?)");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, orderId);
        assertThat(statement.calls("setString").get(1)).containsExactly(2, SUPPLIER_ID);
        assertThat(statement.calls("setObject").get(0)).containsExactly(3, ORDER_DATE);
        assertThat(statement.calls("setBigDecimal").get(0)).containsExactly(4, TOTAL);
        assertThat(statement.calls("setString").get(2)).containsExactly(5, LIBRARIAN);
    }

    @Test
    @DisplayName("insertItem ghi dong hang voi tieu de lay tu database")
    void insertItem_BindsLine() throws Exception {
        PurchaseOrderDao.Item item = new PurchaseOrderDao.Item(DOCUMENT_ID, QUANTITY, UNIT_PRICE);

        dao.insertItem(connection.proxy(Connection.class), ORDER_ID, item, "Lập trình Java");

        assertThat(preparedSql()).containsExactly(
                "INSERT INTO purchase_order_item (id, purchase_order_id, document_id, "
                        + "document_title, quantity, unit_price) VALUES (?, ?, ?, ?, ?, ?)");
        assertThat(statement.calls("setString").get(0)[0]).isEqualTo(1);
        assertThat((String) statement.calls("setString").get(0)[1]).startsWith("POI");
        assertThat(statement.calls("setString").get(1)).containsExactly(2, ORDER_ID);
        assertThat(statement.calls("setString").get(2)).containsExactly(3, DOCUMENT_ID);
        assertThat(statement.calls("setString").get(3)).containsExactly(4, "Lập trình Java");
        assertThat(statement.calls("setInt").get(0)).containsExactly(5, QUANTITY);
        assertThat(statement.calls("setBigDecimal").get(0)).containsExactly(6, UNIT_PRICE);
    }

    @Test
    @DisplayName("documentTitle doc tieu de tai lieu ton tai")
    void documentTitle_ReadsTitle() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.result("getString", "Lập trình Java");

        assertThat(dao.documentTitle(connection.proxy(Connection.class), DOCUMENT_ID))
                .contains("Lập trình Java");
        assertThat(preparedSql()).containsExactly("SELECT title FROM document_item WHERE id = ?");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, DOCUMENT_ID);
    }

    @Test
    @DisplayName("lockOrder khoa dong va doc trang thai")
    void lockOrder_ReadsRow() throws Exception {
        columns.put("id", ORDER_ID);
        columns.put("supplier_id", SUPPLIER_ID);
        columns.put("order_date", ORDER_DATE);
        columns.put("status", "SUBMITTED");
        columns.put("total_cost", TOTAL);
        resultSet.sequence("next", true, false);

        Optional<PurchaseOrderDao.OrderRow> row =
                dao.lockOrder(connection.proxy(Connection.class), ORDER_ID);

        assertThat(row).isPresent();
        assertThat(row.get().status()).isEqualTo(PurchaseState.SUBMITTED);
        assertThat(row.get().orderDate()).isEqualTo(ORDER_DATE);
        assertThat(row.get().totalCost()).isEqualByComparingTo(TOTAL);
        assertThat(preparedSql()).containsExactly(
                "SELECT id, supplier_id, order_date, status, total_cost FROM purchase_order "
                        + "WHERE id = ? FOR UPDATE");
    }

    @Test
    @DisplayName("lockOrder tra rong khi don mua khong ton tai")
    void lockOrder_Missing_ReturnsEmpty() throws Exception {
        resultSet.sequence("next", false);

        assertThat(dao.lockOrder(connection.proxy(Connection.class), ORDER_ID)).isEmpty();
    }

    @Test
    @DisplayName("items doc moi dong hang cua don")
    void items_ReadsLines() throws Exception {
        columns.put("id", "POI1");
        columns.put("document_id", DOCUMENT_ID);
        columns.put("document_title", "Lập trình Java");
        columns.put("quantity", QUANTITY);
        columns.put("unit_price", UNIT_PRICE);
        resultSet.sequence("next", true, false);
        resultSet.on("getInt", args -> columns.get(String.valueOf(args[0])));
        resultSet.on("getBigDecimal", args -> columns.get(String.valueOf(args[0])));

        List<PurchaseItem> items = dao.items(connection.proxy(Connection.class), ORDER_ID);

        assertThat(items).hasSize(1);
        assertThat(items.get(0).documentId()).isEqualTo(DOCUMENT_ID);
        assertThat(items.get(0).quantity()).isEqualTo(QUANTITY);
        assertThat(preparedSql()).containsExactly(
                "SELECT id, document_id, document_title, quantity, unit_price "
                        + "FROM purchase_order_item WHERE purchase_order_id = ? ORDER BY id");
    }

    @Test
    @DisplayName("setAuditActor dat bien phien truoc khi UPDATE trang thai")
    void setAuditActor_SetsSessionVariable() throws Exception {
        dao.setAuditActor(connection.proxy(Connection.class), ADMIN);

        assertThat(preparedSql()).containsExactly("SET @audit_actor = ?");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, ADMIN);
    }

    @Test
    @DisplayName("markSubmitted chi doi status")
    void markSubmitted_UpdatesStatus() throws Exception {
        dao.markSubmitted(connection.proxy(Connection.class), ORDER_ID);

        assertThat(preparedSql()).containsExactly(
                "UPDATE purchase_order SET status = 'SUBMITTED' WHERE id = ? AND status = 'DRAFT'");
    }

    @Test
    @DisplayName("markSubmitted tu choi khi trang thai da doi")
    void markSubmitted_StaleState_Rejected() throws Exception {
        statement.on("executeUpdate", args -> 0);

        assertThatThrownBy(() -> dao.markSubmitted(connection.proxy(Connection.class), ORDER_ID))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("Trạng thái");
    }

    @Test
    @DisplayName("markApproved tu choi khi trang thai da doi")
    void markApproved_StaleState_Rejected() throws Exception {
        statement.on("executeUpdate", args -> 0);

        assertThatThrownBy(() -> dao.markApproved(connection.proxy(Connection.class),
                ORDER_ID, ADMIN, APPROVED_AT))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("Trạng thái");
    }

    @Test
    @DisplayName("markReceived tu choi khi trang thai da doi")
    void markReceived_StaleState_Rejected() throws Exception {
        statement.on("executeUpdate", args -> 0);

        assertThatThrownBy(() -> dao.markReceived(connection.proxy(Connection.class),
                ORDER_ID, APPROVED_AT))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("Trạng thái");
    }

    @Test
    @DisplayName("markCancelled tu choi khi trang thai da doi")
    void markCancelled_StaleState_Rejected() throws Exception {
        statement.on("executeUpdate", args -> 0);

        assertThatThrownBy(() -> dao.markCancelled(connection.proxy(Connection.class),
                ORDER_ID, "Giao trễ"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("Trạng thái");
    }

    @Test
    @DisplayName("markApproved ghi nguoi duyet va thoi diem")
    void markApproved_BindsApprover() throws Exception {
        dao.markApproved(connection.proxy(Connection.class), ORDER_ID, ADMIN, APPROVED_AT);

        assertThat(preparedSql()).containsExactly(
                "UPDATE purchase_order SET status = 'APPROVED', approved_by = ?, approved_at = ? "
                        + "WHERE id = ? AND status = 'SUBMITTED'");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, ADMIN);
        assertThat(statement.calls("setObject").get(0)).containsExactly(2, APPROVED_AT);
        assertThat(statement.calls("setString").get(1)).containsExactly(3, ORDER_ID);
    }

    @Test
    @DisplayName("markReceived ghi thoi diem nhan hang")
    void markReceived_BindsTimestamp() throws Exception {
        dao.markReceived(connection.proxy(Connection.class), ORDER_ID, APPROVED_AT);

        assertThat(preparedSql()).containsExactly(
                "UPDATE purchase_order SET status = 'RECEIVED', received_at = ? "
                        + "WHERE id = ? AND status = 'APPROVED'");
        assertThat(statement.calls("setObject").get(0)).containsExactly(1, APPROVED_AT);
    }

    @Test
    @DisplayName("markCancelled bat buoc ly do")
    void markCancelled_BindsReason() throws Exception {
        dao.markCancelled(connection.proxy(Connection.class), ORDER_ID, "Giao trễ");

        assertThat(preparedSql()).containsExactly(
                "UPDATE purchase_order SET status = 'CANCELLED', cancel_reason = ? "
                        + "WHERE id = ? AND status IN ('DRAFT', 'SUBMITTED', 'APPROVED')");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, "Giao trễ");
    }

    @Test
    @DisplayName("lockBudget khoa ngan sach theo nam tai chinh")
    void lockBudget_LocksYear() throws Exception {
        columns.put("id", "B1");
        columns.put("total_amount", new BigDecimal("1000000.00"));
        columns.put("spent_amount", new BigDecimal("50000.00"));
        resultSet.sequence("next", true, false);

        Optional<PurchaseOrderDao.BudgetRow> budget =
                dao.lockBudget(connection.proxy(Connection.class), FISCAL_YEAR);

        assertThat(budget).isPresent();
        assertThat(budget.get().spentAmount()).isEqualByComparingTo("50000.00");
        assertThat(preparedSql()).containsExactly(
                "SELECT id, total_amount, spent_amount FROM budget WHERE fiscal_year = ? "
                        + "FOR UPDATE");
        assertThat(statement.calls("setInt").get(0)).containsExactly(1, FISCAL_YEAR);
    }

    @Test
    @DisplayName("lockBudget tra rong khi nam chua co ngan sach")
    void lockBudget_Missing_ReturnsEmpty() throws Exception {
        resultSet.sequence("next", false);

        assertThat(dao.lockBudget(connection.proxy(Connection.class), FISCAL_YEAR)).isEmpty();
    }

    @Test
    @DisplayName("addSpent cong don so tien da chi")
    void addSpent_BindsAmount() throws Exception {
        dao.addSpent(connection.proxy(Connection.class), "B1", TOTAL);

        assertThat(preparedSql()).containsExactly(
                "UPDATE budget SET spent_amount = spent_amount + ? WHERE id = ?");
        assertThat(statement.calls("setBigDecimal").get(0)).containsExactly(1, TOTAL);
        assertThat(statement.calls("setString").get(0)).containsExactly(2, "B1");
    }

    @Test
    @DisplayName("lockSlotWithRoom chon o ke dau tien con cho va khoa no")
    void lockSlotWithRoom_LocksFirstFreeSlot() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.result("getString", SLOT_ID);

        assertThat(dao.lockSlotWithRoom(connection.proxy(Connection.class), POLICY_ID)).contains(SLOT_ID);
        assertThat(preparedSql()).containsExactly(
                "SELECT s.id FROM slot s "
                        + "JOIN shelf sh ON sh.id = s.shelf_id "
                        + "JOIN zone z ON z.id = sh.zone_id "
                        + "WHERE z.loan_policy_id = ? "
                        + "AND (SELECT COUNT(*) FROM document_copy c "
                        + "WHERE c.slot_id = s.id AND c.status <> 'DISCARDED') < s.capacity "
                        + "ORDER BY s.id LIMIT 1 FOR UPDATE");
        assertThat(statement.calls("setString")).hasSize(1);
    }

    @Test
    @DisplayName("lockSlotWithRoom tra rong khi het o ke")
    void lockSlotWithRoom_AllFull_ReturnsEmpty() throws Exception {
        resultSet.sequence("next", false);

        assertThat(dao.lockSlotWithRoom(connection.proxy(Connection.class), POLICY_ID)).isEmpty();
    }

    @Test
    @DisplayName("supplierExists tim theo khoa chinh")
    void supplierExists_QueriesById() throws Exception {
        resultSet.sequence("next", true, false);

        assertThat(dao.supplierExists(connection.proxy(Connection.class), SUPPLIER_ID)).isTrue();
        assertThat(preparedSql()).containsExactly("SELECT id FROM supplier WHERE id = ?");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, SUPPLIER_ID);
    }

    @Test
    @DisplayName("actorRole doc vai tro tu bang person")
    void actorRole_ReadsStoredRole() throws Exception {
        columns.put("role", "ADMIN");
        resultSet.sequence("next", true, false);

        assertThat(dao.actorRole(connection.proxy(Connection.class), ADMIN))
                .contains(Role.ADMIN);
        assertThat(preparedSql()).containsExactly("SELECT `role` FROM person WHERE id = ?");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, ADMIN);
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
        LibraryException rejection = new LibraryException("Hết ô kệ");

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

    private Object columnValue(Object[] arguments) {
        Object key = arguments[0];
        if (key instanceof Integer) {
            return columns.values().stream().findFirst().orElse(null);
        }
        return columns.get(String.valueOf(key));
    }
}
