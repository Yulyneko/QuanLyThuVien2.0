package quanlythuvien.dao;

import quanlythuvien.model.LoanStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * JDBC implementation of {@link ReportDao}.
 */
public final class JdbcReportDao implements ReportDao {

    private static final String READ_FAILED = "Không đọc được dữ liệu báo cáo";

    private static final int MIN_LIMIT = 1;
    private static final int MAX_LIMIT = 500;

    private static final String TOP_BOOKS_SELECT =
            "SELECT d.id AS document_id, d.title, d.doc_type, COUNT(l.id) AS loan_count "
                    + "FROM document_item d "
                    + "LEFT JOIN document_copy c ON c.document_id = d.id "
                    + "LEFT JOIN loan l ON l.copy_id = c.id "
                    + "GROUP BY d.id, d.title, d.doc_type "
                    + "ORDER BY loan_count DESC, d.title, d.id ";

    private static final String TOP_BOOKS_SQL = TOP_BOOKS_SELECT + "LIMIT ?";

    private static final String TOP_BOOKS_PAGE_SQL = TOP_BOOKS_SELECT + "LIMIT ? OFFSET ?";

    private static final String TOP_BOOKS_COUNT_SQL = "SELECT COUNT(*) FROM document_item";

    private static final String OVERDUE_SELECT =
            "SELECT l.id AS loan_id, l.reader_id, p.full_name, rd.card_number, "
                    + "d.title, c.barcode, l.due_date, l.status, "
                    + "DATEDIFF(?, l.due_date) AS days_late "
                    + "FROM loan l "
                    + "JOIN document_copy c ON c.id = l.copy_id "
                    + "JOIN document_item d ON d.id = c.document_id "
                    + "JOIN person p ON p.id = l.reader_id "
                    + "LEFT JOIN reader_detail rd ON rd.person_id = l.reader_id "
                    + "WHERE l.status IN ('BORROWED', 'OVERDUE') AND l.due_date < ? "
                    + "ORDER BY l.due_date, l.id";

    private static final String OVERDUE_SQL = OVERDUE_SELECT;

    private static final String OVERDUE_PAGE_SQL = OVERDUE_SELECT + " LIMIT ? OFFSET ?";

    private static final String OVERDUE_COUNT_SQL =
            "SELECT COUNT(*) FROM loan l "
                    + "WHERE l.status IN ('BORROWED', 'OVERDUE') AND l.due_date < ?";

    private static final String ACTIVE_READERS_SQL =
            "SELECT p.id AS reader_id, p.full_name, rd.card_number, COUNT(l.id) AS loan_count "
                    + "FROM loan l "
                    + "JOIN person p ON p.id = l.reader_id "
                    + "LEFT JOIN reader_detail rd ON rd.person_id = p.id "
                    + "GROUP BY p.id, p.full_name, rd.card_number "
                    + "ORDER BY loan_count DESC, p.full_name, p.id "
                    + "LIMIT ?";

    private static final String INVENTORY_SQL =
            "SELECT d.id AS document_id, d.title, d.doc_type, "
                    + "COUNT(c.id) AS total_copies, "
                    + "COUNT(CASE WHEN c.status = 'AVAILABLE' THEN 1 END) AS available_copies, "
                    + "COUNT(CASE WHEN c.status = 'ON_LOAN' THEN 1 END) AS on_loan_copies "
                    + "FROM document_item d "
                    + "LEFT JOIN document_copy c ON c.document_id = d.id "
                    + "GROUP BY d.id, d.title, d.doc_type "
                    + "ORDER BY d.title, d.id";

    private final ConnectionProvider connectionProvider;

    /**
     * Creates the DAO.
     *
     * @param connectionProvider source of pooled connections
     */
    public JdbcReportDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public List<TopBook> topBooks(int limit) {
        List<TopBook> rows = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(TOP_BOOKS_SQL)) {
            statement.setInt(1, clamp(limit));
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    rows.add(mapTopBook(resultSet));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
        return rows;
    }

    @Override
    public List<TopBook> topBooksPage(int limit, int offset) {
        List<TopBook> rows = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(TOP_BOOKS_PAGE_SQL)) {
            statement.setInt(1, clamp(limit));
            statement.setInt(2, clampOffset(offset));
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    rows.add(mapTopBook(resultSet));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
        return rows;
    }

    @Override
    public long countTopBooks() {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(TOP_BOOKS_COUNT_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            return resultSet.next() ? resultSet.getLong(1) : 0L;
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
    }

    @Override
    public List<OverdueLoan> overdue(LocalDate today) {
        Objects.requireNonNull(today, "today");
        List<OverdueLoan> rows = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(OVERDUE_SQL)) {
            statement.setObject(1, today);
            statement.setObject(2, today);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    rows.add(mapOverdue(resultSet));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
        return rows;
    }

    @Override
    public List<OverdueLoan> overduePage(LocalDate today, int limit, int offset) {
        Objects.requireNonNull(today, "today");
        List<OverdueLoan> rows = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(OVERDUE_PAGE_SQL)) {
            statement.setObject(1, today);
            statement.setObject(2, today);
            statement.setInt(3, clamp(limit));
            statement.setInt(4, clampOffset(offset));
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    rows.add(mapOverdue(resultSet));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
        return rows;
    }

    @Override
    public long countOverdue(LocalDate today) {
        Objects.requireNonNull(today, "today");
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(OVERDUE_COUNT_SQL)) {
            statement.setObject(1, today);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
    }

    @Override
    public List<ActiveReader> activeReaders(int limit) {
        List<ActiveReader> rows = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(ACTIVE_READERS_SQL)) {
            statement.setInt(1, clamp(limit));
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    rows.add(new ActiveReader(resultSet.getString("reader_id"),
                            resultSet.getString("full_name"),
                            resultSet.getString("card_number"),
                            resultSet.getLong("loan_count")));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
        return rows;
    }

    @Override
    public List<InventoryRow> inventory() {
        List<InventoryRow> rows = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(INVENTORY_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                rows.add(new InventoryRow(resultSet.getString("document_id"),
                        resultSet.getString("title"), resultSet.getString("doc_type"),
                        resultSet.getLong("total_copies"),
                        resultSet.getLong("available_copies"),
                        resultSet.getLong("on_loan_copies")));
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
        return rows;
    }

    private static TopBook mapTopBook(ResultSet resultSet) throws SQLException {
        return new TopBook(resultSet.getString("document_id"),
                resultSet.getString("title"), resultSet.getString("doc_type"),
                resultSet.getLong("loan_count"));
    }

    private static OverdueLoan mapOverdue(ResultSet resultSet) throws SQLException {
        return new OverdueLoan(resultSet.getString("loan_id"),
                resultSet.getString("reader_id"),
                resultSet.getString("full_name"),
                resultSet.getString("card_number"),
                resultSet.getString("title"),
                resultSet.getString("barcode"),
                resultSet.getDate("due_date").toLocalDate(),
                LoanStatus.valueOf(resultSet.getString("status")),
                resultSet.getInt("days_late"));
    }

    private static int clamp(int limit) {
        return Math.max(MIN_LIMIT, Math.min(limit, MAX_LIMIT));
    }

    private static int clampOffset(int offset) {
        return Math.max(0, offset);
    }
}
