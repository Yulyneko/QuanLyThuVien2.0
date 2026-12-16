package quanlythuvien.dao;

import quanlythuvien.model.Page;
import quanlythuvien.model.PurchaseItem;
import quanlythuvien.model.PurchaseOrder;
import quanlythuvien.model.PurchaseState;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Read-side SQL for {@link JdbcPurchaseOrderDao}: the paged list and one order.
 * <p>
 * Kept out of the DAO so the write side stays small enough for the PMD method
 * budget, and so the three statements that share {@code SUMMARY_SELECT} live
 * next to each other.
 * </p>
 */
final class PurchaseOrderQueries {

    private static final String SUMMARY_SELECT =
            "SELECT o.id, o.supplier_id, s.name AS supplier_name, o.order_date, o.status, "
                    + "o.total_cost, o.created_by, o.approved_by, o.approved_at, o.received_at, "
                    + "o.cancel_reason "
                    + "FROM purchase_order o JOIN supplier s ON s.id = o.supplier_id";

    private static final String STATUS_FILTER = " WHERE (? IS NULL OR o.status = ?)";

    private static final String COUNT_SQL =
            "SELECT COUNT(*) FROM purchase_order o" + STATUS_FILTER;

    private static final String ORDER_BY = " ORDER BY o.order_date DESC, o.id DESC";

    private static final int FILTER_BIND_COUNT = 2;

    private PurchaseOrderQueries() {
    }

    /**
     * One page of orders, newest first.
     *
     * @param connection connection to read on
     * @param statusName status filter, {@code null} for every status
     * @param pageNumber 1-based page number
     * @param pageSize   rows per page
     * @return the page with its total row count
     * @throws SQLException when a query fails
     */
    static Page<PurchaseOrder> page(Connection connection, String statusName,
                                    int pageNumber, int pageSize) throws SQLException {
        long offset = (long) (pageNumber - 1) * pageSize;
        long total = count(connection, statusName);
        List<PurchaseOrder> orders = readPage(connection, statusName, pageSize, offset);
        return new Page<>(orders, pageNumber, pageSize, total);
    }

    /**
     * One order header, without its items.
     *
     * @param connection connection to read on
     * @param orderId    order primary key
     * @return the header, empty when no row matches
     * @throws SQLException when the query fails
     */
    static Optional<PurchaseOrder> header(Connection connection, String orderId)
            throws SQLException {
        String sql = SUMMARY_SELECT + " WHERE o.id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? Optional.of(mapOrder(resultSet, List.of()))
                        : Optional.empty();
            }
        }
    }

    /**
     * Copies a header with a different item list.
     *
     * @param header source header
     * @param items  items to attach
     * @return a new record, since {@link PurchaseOrder} is immutable
     */
    static PurchaseOrder withItems(PurchaseOrder header, List<PurchaseItem> items) {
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

    static void setNullableString(PreparedStatement statement, int index, String value)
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
