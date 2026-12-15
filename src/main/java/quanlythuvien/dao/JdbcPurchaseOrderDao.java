package quanlythuvien.dao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.model.Page;
import quanlythuvien.model.PurchaseItem;
import quanlythuvien.model.PurchaseOrder;
import quanlythuvien.model.PurchaseState;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC implementation of {@link PurchaseOrderDao}.
 * <p>
 * The budget of the order year is locked before approval and receiving, and
 * the first free slot is locked for every copy, so concurrent requests cannot
 * overspend the budget or overfill a shelf. Every status UPDATE is preceded by
 * {@code SET @audit_actor = ?} on the same connection (R40).
 * </p>
 */
public final class JdbcPurchaseOrderDao implements PurchaseOrderDao {

    private static final Logger log = LoggerFactory.getLogger(JdbcPurchaseOrderDao.class);

    private static final String TRANSACTION_FAILED = "Không hoàn tất được giao dịch mua sắm";
    private static final String READ_FAILED = "Không đọc được danh sách đơn mua";
    private static final String LOOKUP_FAILED = "Không đọc được đơn mua";

    private static final String INSERT_ORDER =
            "INSERT INTO purchase_order (id, supplier_id, order_date, status, total_cost, created_by) "
                    + "VALUES (?, ?, ?, 'DRAFT', ?, ?)";

    private static final String INSERT_ITEM =
            "INSERT INTO purchase_order_item "
                    + "(id, purchase_order_id, document_id, document_title, quantity, unit_price) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";

    private static final String DOCUMENT_TITLE =
            "SELECT title FROM document_item WHERE id = ?";

    private static final String LOCK_ORDER =
            "SELECT id, supplier_id, order_date, status, total_cost FROM purchase_order "
                    + "WHERE id = ? FOR UPDATE";

    private static final String ORDER_ITEMS =
            "SELECT id, document_id, document_title, quantity, unit_price "
                    + "FROM purchase_order_item WHERE purchase_order_id = ? ORDER BY id";

    private static final String SET_AUDIT_ACTOR = "SET @audit_actor = ?";

    private static final String RESET_AUDIT_ACTOR = "SET @audit_actor = NULL";

    private static final String SUPPLIER_EXISTS = "SELECT id FROM supplier WHERE id = ?";

    private static final String SUBMIT_ORDER =
            "UPDATE purchase_order SET status = 'SUBMITTED' WHERE id = ? AND status = 'DRAFT'";

    private static final String APPROVE_ORDER =
            "UPDATE purchase_order SET status = 'APPROVED', approved_by = ?, approved_at = ? "
                    + "WHERE id = ? AND status = 'SUBMITTED'";

    private static final String RECEIVE_ORDER =
            "UPDATE purchase_order SET status = 'RECEIVED', received_at = ? "
                    + "WHERE id = ? AND status = 'APPROVED'";

    private static final String CANCEL_ORDER =
            "UPDATE purchase_order SET status = 'CANCELLED', cancel_reason = ? "
                    + "WHERE id = ? AND status IN ('DRAFT', 'SUBMITTED', 'APPROVED')";

    private static final String LOCK_BUDGET =
            "SELECT id, total_amount, spent_amount FROM budget WHERE fiscal_year = ? FOR UPDATE";

    private static final String ADD_SPENT =
            "UPDATE budget SET spent_amount = spent_amount + ? WHERE id = ?";

    private static final String FREE_SLOT =
            "SELECT s.id FROM slot s "
                    + "JOIN shelf sh ON sh.id = s.shelf_id "
                    + "JOIN zone z ON z.id = sh.zone_id "
                    + "WHERE z.is_hold_area = FALSE "
                    + "AND (SELECT COUNT(*) FROM document_copy c "
                    + "WHERE c.slot_id = s.id AND c.status <> 'DISCARDED') < s.capacity "
                    + "ORDER BY s.id LIMIT 1 FOR UPDATE";

    private static final String SUMMARY_SELECT =
            "SELECT o.id, o.supplier_id, s.name AS supplier_name, o.order_date, o.status, "
                    + "o.total_cost, o.created_by, o.approved_by, o.approved_at, o.received_at, "
                    + "o.cancel_reason "
                    + "FROM purchase_order o JOIN supplier s ON s.id = o.supplier_id";

    private static final String STATUS_FILTER = " WHERE (? IS NULL OR o.status = ?)";

    private static final String COUNT_SQL =
            "SELECT COUNT(*) FROM purchase_order WHERE (? IS NULL OR status = ?)";

    private static final String ORDER_BY = " ORDER BY o.order_date DESC, o.id DESC";

    private static final int FILTER_BIND_COUNT = 2;

    private final ConnectionProvider connectionProvider;

    /**
     * Creates the DAO.
     *
     * @param connectionProvider source of pooled connections
     */
    public JdbcPurchaseOrderDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public <T> T inTransaction(Work<T> work) {
        Objects.requireNonNull(work, "work");
        try (Connection connection = connectionProvider.getConnection()) {
            boolean committed = false;
            boolean rolledBack = false;
            try {
                connection.setAutoCommit(false);
                try {
                    T result = work.run(connection);
                    connection.commit();
                    committed = true;
                    return result;
                } catch (SQLException e) {
                    TransactionSupport.rollback(connection, e);
                    rolledBack = true;
                    throw new DataAccessException(TRANSACTION_FAILED, e);
                } catch (RuntimeException e) {
                    TransactionSupport.rollback(connection, e);
                    rolledBack = true;
                    throw e;
                }
            } finally {
                if (!committed && !rolledBack) {
                    TransactionSupport.rollbackQuietly(connection);
                }
                resetAuditActor(connection);
                TransactionSupport.resetAutoCommit(connection);
            }
        } catch (SQLException e) {
            throw new DataAccessException(TRANSACTION_FAILED, e);
        }
    }

    @Override
    public String insertOrder(Connection connection, DraftOrder draft) throws SQLException {
        String orderId = GeneratedIds.purchaseOrderId();
        try (PreparedStatement statement = connection.prepareStatement(INSERT_ORDER)) {
            statement.setString(1, orderId);
            statement.setString(2, draft.supplierId());
            statement.setObject(3, draft.orderDate());
            statement.setBigDecimal(4, draft.totalCost());
            setNullableString(statement, 5, draft.createdBy());
            statement.executeUpdate();
        }
        return orderId;
    }

    @Override
    public void insertItem(Connection connection, String orderId, Item item, String documentTitle)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_ITEM)) {
            statement.setString(1, GeneratedIds.purchaseItemId());
            statement.setString(2, orderId);
            statement.setString(3, item.documentId());
            statement.setString(4, documentTitle);
            statement.setInt(5, item.quantity());
            statement.setBigDecimal(6, item.unitPrice());
            statement.executeUpdate();
        }
    }

    @Override
    public Optional<String> documentTitle(Connection connection, String documentId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(DOCUMENT_TITLE)) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(resultSet.getString(1)) : Optional.empty();
            }
        }
    }

    @Override
    public Optional<OrderRow> lockOrder(Connection connection, String orderId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_ORDER)) {
            statement.setString(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(new OrderRow(
                        resultSet.getString("id"),
                        resultSet.getString("supplier_id"),
                        resultSet.getObject("order_date", LocalDate.class),
                        PurchaseState.valueOf(resultSet.getString("status")),
                        resultSet.getBigDecimal("total_cost")));
            }
        }
    }

    @Override
    public List<PurchaseItem> items(Connection connection, String orderId) throws SQLException {
        List<PurchaseItem> items = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(ORDER_ITEMS)) {
            statement.setString(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    items.add(new PurchaseItem(
                            resultSet.getString("id"),
                            resultSet.getString("document_id"),
                            resultSet.getString("document_title"),
                            resultSet.getInt("quantity"),
                            resultSet.getBigDecimal("unit_price")));
                }
            }
        }
        return items;
    }

    @Override
    public void setAuditActor(Connection connection, String actorId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SET_AUDIT_ACTOR)) {
            statement.setString(1, actorId);
            statement.executeUpdate();
        }
    }

    @Override
    public void markSubmitted(Connection connection, String orderId) throws SQLException {
        expectSingleRow(SUBMIT_ORDER, connection, orderId);
    }

    @Override
    public void markApproved(Connection connection, String orderId, String actorId,
                             LocalDateTime approvedAt) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(APPROVE_ORDER)) {
            statement.setString(1, actorId);
            statement.setObject(2, approvedAt);
            statement.setString(3, orderId);
            requireOneRow(statement.executeUpdate());
        }
    }

    @Override
    public void markReceived(Connection connection, String orderId, LocalDateTime receivedAt)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(RECEIVE_ORDER)) {
            statement.setObject(1, receivedAt);
            statement.setString(2, orderId);
            requireOneRow(statement.executeUpdate());
        }
    }

    @Override
    public void markCancelled(Connection connection, String orderId, String reason)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(CANCEL_ORDER)) {
            statement.setString(1, reason);
            statement.setString(2, orderId);
            requireOneRow(statement.executeUpdate());
        }
    }

    private static void expectSingleRow(String sql, Connection connection, String orderId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, orderId);
            requireOneRow(statement.executeUpdate());
        }
    }

    private static void requireOneRow(int updated) throws SQLException {
        if (updated != 1) {
            throw new SQLException("Trạng thái đơn mua đã thay đổi, không cập nhật được");
        }
    }

    @Override
    public Optional<BudgetRow> lockBudget(Connection connection, int fiscalYear)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_BUDGET)) {
            statement.setInt(1, fiscalYear);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(new BudgetRow(
                        resultSet.getString("id"),
                        resultSet.getBigDecimal("total_amount"),
                        resultSet.getBigDecimal("spent_amount")));
            }
        }
    }

    @Override
    public void addSpent(Connection connection, String budgetId, BigDecimal amount)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(ADD_SPENT)) {
            statement.setBigDecimal(1, amount);
            statement.setString(2, budgetId);
            statement.executeUpdate();
        }
    }

    @Override
    public Optional<String> lockSlotWithRoom(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(FREE_SLOT)) {
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(resultSet.getString(1)) : Optional.empty();
            }
        }
    }

    @Override
    public boolean supplierExists(Connection connection, String supplierId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SUPPLIER_EXISTS)) {
            statement.setString(1, supplierId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private static void resetAuditActor(Connection connection) {
        try (PreparedStatement statement = connection.prepareStatement(RESET_AUDIT_ACTOR)) {
            statement.executeUpdate();
        } catch (SQLException e) {
            log.warn("Could not reset @audit_actor on the purchase connection", e);
        }
    }

    @Override
    public Page<PurchaseOrder> page(PurchaseState status, int page, int size) {
        String statusName = status == null ? null : status.name();
        int pageNumber = Math.max(page, 1);
        int pageSize = Math.max(size, 1);
        long offset = (long) (pageNumber - 1) * pageSize;
        try (Connection connection = connectionProvider.getConnection()) {
            long total = count(connection, statusName);
            List<PurchaseOrder> orders = readPage(connection, statusName, pageSize, offset);
            return new Page<>(orders, pageNumber, pageSize, total);
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
    }

    @Override
    public Optional<PurchaseOrder> find(String orderId) {
        if (orderId == null || orderId.isBlank()) {
            return Optional.empty();
        }
        String id = orderId.trim();
        String sql = SUMMARY_SELECT + " WHERE o.id = ?";
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                PurchaseOrder header = mapOrder(resultSet, List.of());
                return Optional.of(withItems(header, items(connection, id)));
            }
        } catch (SQLException e) {
            throw new DataAccessException(LOOKUP_FAILED, e);
        }
    }

    private static PurchaseOrder withItems(PurchaseOrder header, List<PurchaseItem> items) {
        return new PurchaseOrder(header.id(), header.supplierId(), header.supplierName(),
                header.orderDate(), header.status(), header.totalCost(), header.createdBy(),
                header.approvedBy(), header.approvedAt(), header.receivedAt(),
                header.cancelReason(), items);
    }

    private static long count(Connection connection, String statusName) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(COUNT_SQL)) {
            bindStatus(statement, statusName, 1);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : 0L;
            }
        }
    }

    private static List<PurchaseOrder> readPage(Connection connection, String statusName,
                                                int size, long offset) throws SQLException {
        List<PurchaseOrder> orders = new ArrayList<>();
        String sql = SUMMARY_SELECT + STATUS_FILTER + ORDER_BY + " LIMIT ? OFFSET ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int next = bindStatus(statement, statusName, 1);
            statement.setInt(next, size);
            statement.setLong(next + 1, offset);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    orders.add(mapOrder(resultSet, List.of()));
                }
            }
        }
        return orders;
    }

    private static int bindStatus(PreparedStatement statement, String statusName, int start)
            throws SQLException {
        setNullableString(statement, start, statusName);
        setNullableString(statement, start + 1, statusName);
        return start + FILTER_BIND_COUNT;
    }

    private static void setNullableString(PreparedStatement statement, int index, String value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.VARCHAR);
            return;
        }
        statement.setString(index, value);
    }

    private static PurchaseOrder mapOrder(ResultSet resultSet, List<PurchaseItem> items)
            throws SQLException {
        return new PurchaseOrder(
                resultSet.getString("id"),
                resultSet.getString("supplier_id"),
                resultSet.getString("supplier_name"),
                resultSet.getObject("order_date", LocalDate.class),
                PurchaseState.valueOf(resultSet.getString("status")),
                resultSet.getBigDecimal("total_cost"),
                resultSet.getString("created_by"),
                resultSet.getString("approved_by"),
                resultSet.getObject("approved_at", LocalDateTime.class),
                resultSet.getObject("received_at", LocalDateTime.class),
                resultSet.getString("cancel_reason"),
                items);
    }
}
