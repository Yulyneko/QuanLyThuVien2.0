package quanlythuvien.dao;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.PurchaseState;
import quanlythuvien.service.ClockProvider;
import quanlythuvien.service.LibraryException;
import quanlythuvien.service.ProcurementService;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Real-database proof of the receiving transaction (R41/R42).
 * <p>
 * Runs only when {@code DB_IT_URL} is set, so the default build needs no
 * database; the CI profile that provisions Testcontainers arrives with the
 * infrastructure task. It seeds its own catalogue rows, exercises the service
 * against the canonical schema (triggers included) and removes everything it
 * created.
 * </p>
 */
@Tag("integration")
@DisplayName("PurchaseReceiveIT - nhan hang tren DB that")
class PurchaseReceiveIT {

    private static final String SUPPLIER_ID = "ITSUP1";
    private static final String ADMIN_ID = "ITADM1";
    private static final String SLOT_ID = "ITSLOT1";
    private static final String SHELF_ID = "ITSHELF1";
    private static final String ZONE_ID = "ITZONE1";
    private static final String POLICY_ID = "ITPOL1";
    private static final String BUDGET_ID = "ITBUD1";
    private static final String DOC_ONE = "ITDOC1";
    private static final String DOC_TWO = "ITDOC2";
    private static final int FISCAL_YEAR = 2099;
    private static final int ORDER_QUANTITY = 2;
    private static final BigDecimal DOCUMENT_PRICE = new BigDecimal("50000.00");
    private static final BigDecimal BUDGET_TOTAL = new BigDecimal("100000000.00");

    private static HikariDataSource dataSource;
    private final List<String> createdOrders = new ArrayList<>();

    @BeforeAll
    static void openPool() {
        String url = System.getenv("DB_IT_URL");
        assumeTrue(url != null && !url.isBlank(),
                "DB_IT_URL is not set, skipping the real-database test");
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(System.getenv().getOrDefault("DB_IT_USER", "root"));
        config.setPassword(System.getenv().getOrDefault("DB_IT_PASSWORD", ""));
        config.setMaximumPoolSize(4);
        dataSource = new HikariDataSource(config);
    }

    @BeforeEach
    void seed() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            execute(connection,
                    "INSERT IGNORE INTO loan_policy (id, name, loan_days, max_renewals) "
                            + "VALUES (?, 'IT policy', 14, 1)", POLICY_ID);
            execute(connection,
                    "INSERT IGNORE INTO zone (id, name, loan_policy_id, is_hold_area) "
                            + "VALUES (?, 'IT zone', ?, FALSE)", ZONE_ID, POLICY_ID);
            execute(connection,
                    "INSERT IGNORE INTO shelf (id, zone_id, code, name) "
                            + "VALUES (?, ?, 'ITK', 'IT shelf')", SHELF_ID, ZONE_ID);
            execute(connection,
                    "INSERT IGNORE INTO slot (id, shelf_id, row_code, code, capacity) "
                            + "VALUES (?, ?, 'ITD', 'ITO', ?)", SLOT_ID, SHELF_ID, ORDER_QUANTITY);
            execute(connection,
                    "INSERT IGNORE INTO document_item "
                            + "(id, doc_type, title, price, loan_policy_id) VALUES "
                            + "(?, 'BOOK', 'IT book one', ?, ?), "
                            + "(?, 'BOOK', 'IT book two', ?, ?)",
                    DOC_ONE, DOCUMENT_PRICE, POLICY_ID, DOC_TWO, DOCUMENT_PRICE, POLICY_ID);
            execute(connection,
                    "INSERT IGNORE INTO person "
                            + "(id, person_type, `role`, username, password_hash, full_name) "
                            + "VALUES (?, 'ADMIN', 'ADMIN', 'itadmin', 'x', 'IT Admin')", ADMIN_ID);
            execute(connection,
                    "INSERT IGNORE INTO supplier (id, name) VALUES (?, 'IT supplier')", SUPPLIER_ID);
            execute(connection,
                    "INSERT IGNORE INTO budget (id, fiscal_year, total_amount, spent_amount) "
                            + "VALUES (?, ?, ?, 0)", BUDGET_ID, FISCAL_YEAR, BUDGET_TOTAL);
        }
    }

    @AfterEach
    void cleanUp() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "DELETE FROM document_copy WHERE document_id IN (?, ?)",
                    DOC_ONE, DOC_TWO);
            for (String orderId : createdOrders) {
                execute(connection,
                        "DELETE FROM purchase_order_item WHERE purchase_order_id = ?", orderId);
                execute(connection, "DELETE FROM audit_log WHERE entity_id = ?", orderId);
                execute(connection, "DELETE FROM purchase_order WHERE id = ?", orderId);
            }
            createdOrders.clear();
            execute(connection, "DELETE FROM budget WHERE id = ?", BUDGET_ID);
        }
    }

    @Test
    @DisplayName("receive tao du ban sao, cong ngan sach va ghi audit that")
    void receive_CreatesCopiesAndDebitsBudget() throws Exception {
        ProcurementService service = newService();
        String orderId = draft(service, DOC_ONE, ORDER_QUANTITY);
        service.submit(orderId, ADMIN_ID);
        service.approve(orderId, ADMIN_ID);

        service.receive(orderId, ADMIN_ID);

        try (Connection connection = dataSource.getConnection()) {
            assertThat(copiesOf(connection, DOC_ONE)).hasSize(ORDER_QUANTITY);
            assertThat(allBarcodesUnique(connection)).isTrue();
            assertThat(budgetSpent(connection)).isEqualByComparingTo("100000.00");
            assertThat(orderStatus(connection, orderId)).isEqualTo(PurchaseState.RECEIVED);
            assertThat(auditActors(connection, orderId)).isNotEmpty().containsOnly(ADMIN_ID);
        }
    }

    @Test
    @DisplayName("audit ghi dung action cho tung buoc submit/approve/receive va cancel")
    void audit_UsesTransitionActionNotNewStatus() throws Exception {
        ProcurementService service = newService();
        String orderId = draft(service, DOC_ONE, ORDER_QUANTITY);
        service.submit(orderId, ADMIN_ID);
        service.approve(orderId, ADMIN_ID);
        service.receive(orderId, ADMIN_ID);

        String cancelledOrderId = draft(service, DOC_TWO, 1);
        service.cancel(cancelledOrderId, "het nhu cau", ADMIN_ID);

        try (Connection connection = dataSource.getConnection()) {
            assertThat(auditActions(connection, orderId)).containsExactlyInAnyOrder(
                    "SUBMIT_PURCHASE_ORDER", "APPROVE_PURCHASE_ORDER", "RECEIVE_PURCHASE_ORDER");
            assertThat(auditActions(connection, cancelledOrderId))
                    .containsExactly("CANCEL_PURCHASE_ORDER");
        }
    }

    @Test
    @DisplayName("het cho ke thi rollback ca transaction, khong tao ban sao va khong tru ngan sach")
    void receive_WhenSlotIsFull_RollsBackEverything() throws Exception {
        ProcurementService service = newService();
        String firstOrder = draft(service, DOC_ONE, ORDER_QUANTITY);
        service.submit(firstOrder, ADMIN_ID);
        service.approve(firstOrder, ADMIN_ID);
        service.receive(firstOrder, ADMIN_ID);

        int overflowingQuantity;
        try (Connection connection = dataSource.getConnection()) {
            overflowingQuantity = freeRoom(connection) + 1;
        }
        String secondOrder = draft(service, DOC_TWO, overflowingQuantity);
        service.submit(secondOrder, ADMIN_ID);
        service.approve(secondOrder, ADMIN_ID);

        assertThatThrownBy(() -> service.receive(secondOrder, ADMIN_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("kệ");

        try (Connection connection = dataSource.getConnection()) {
            assertThat(copiesOf(connection, DOC_TWO)).isEmpty();
            assertThat(budgetSpent(connection))
                    .isEqualByComparingTo(DOCUMENT_PRICE.multiply(
                            BigDecimal.valueOf(ORDER_QUANTITY)));
            assertThat(orderStatus(connection, secondOrder)).isEqualTo(PurchaseState.APPROVED);
        }
    }

    private String draft(ProcurementService service, String documentId, int quantity) {
        String orderId = service.createDraft(SUPPLIER_ID,
                List.of(new PurchaseOrderDao.Item(documentId, quantity, DOCUMENT_PRICE)),
                ADMIN_ID);
        createdOrders.add(orderId);
        return orderId;
    }

    private static ProcurementService newService() {
        ConnectionProvider provider = dataSource::getConnection;
        ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
        LocalDateTime now = LocalDate.of(FISCAL_YEAR, 12, 10).atTime(10, 0);
        Clock clock = Clock.fixed(now.atZone(zone).toInstant(), zone);
        return new ProcurementService(new JdbcPurchaseOrderDao(provider),
                new JdbcCopyDao(provider), ClockProvider.of(clock));
    }

    @AfterAll
    static void removeSeed() throws SQLException {
        if (dataSource == null) {
            return;
        }
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "DELETE FROM document_copy WHERE document_id IN (?, ?)",
                    DOC_ONE, DOC_TWO);
            execute(connection, "DELETE FROM audit_log WHERE actor_id = ?", ADMIN_ID);
            execute(connection, "DELETE FROM budget WHERE id = ?", BUDGET_ID);
            execute(connection, "DELETE FROM supplier WHERE id = ?", SUPPLIER_ID);
            execute(connection, "DELETE FROM document_item WHERE id IN (?, ?)", DOC_ONE, DOC_TWO);
            execute(connection, "DELETE FROM person WHERE id = ?", ADMIN_ID);
            execute(connection, "DELETE FROM slot WHERE id = ?", SLOT_ID);
            execute(connection, "DELETE FROM shelf WHERE id = ?", SHELF_ID);
            execute(connection, "DELETE FROM zone WHERE id = ?", ZONE_ID);
            execute(connection, "DELETE FROM loan_policy WHERE id = ?", POLICY_ID);
        }
        dataSource.close();
    }

    private static List<String> copiesOf(Connection connection, String documentId)
            throws SQLException {
        List<String> ids = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id FROM document_copy WHERE document_id = ? ORDER BY id")) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    ids.add(resultSet.getString(1));
                }
            }
        }
        return ids;
    }

    private static boolean allBarcodesUnique(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(
                     "SELECT COUNT(*) = COUNT(DISTINCT barcode) FROM document_copy")) {
            return resultSet.next() && resultSet.getBoolean(1);
        }
    }

    private static int freeRoom(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(
                     "SELECT COALESCE(SUM(s.capacity - (SELECT COUNT(*) FROM document_copy c "
                             + "WHERE c.slot_id = s.id AND c.status <> 'DISCARDED')), 0) "
                             + "FROM slot s")) {
            return resultSet.next() ? Math.max(0, resultSet.getInt(1)) : 0;
        }
    }

    private static BigDecimal budgetSpent(Connection connection) throws SQLException {        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT spent_amount FROM budget WHERE id = ?")) {
            statement.setString(1, BUDGET_ID);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                return resultSet.getBigDecimal(1);
            }
        }
    }

    private static PurchaseState orderStatus(Connection connection, String orderId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT status FROM purchase_order WHERE id = ?")) {
            statement.setString(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                return PurchaseState.valueOf(resultSet.getString(1));
            }
        }
    }

    private static List<String> auditActors(Connection connection, String orderId)
            throws SQLException {
        return auditColumn(connection, "actor_id", orderId);
    }

    private static List<String> auditActions(Connection connection, String orderId)
            throws SQLException {
        return auditColumn(connection, "action", orderId);
    }

    private static List<String> auditColumn(Connection connection, String column, String orderId)
            throws SQLException {
        List<String> values = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT " + column + " FROM audit_log WHERE entity_id = ?")) {
            statement.setString(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    values.add(resultSet.getString(1));
                }
            }
        }
        return values;
    }

    private static void execute(Connection connection, String sql, Object... params)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < params.length; index++) {
                statement.setObject(index + 1, params[index]);
            }
            statement.executeUpdate();
        }
    }
}
