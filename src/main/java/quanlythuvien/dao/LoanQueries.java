package quanlythuvien.dao;

import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.LoanSummary;
import quanlythuvien.model.Page;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Read-side SQL for {@link JdbcLoanDao}: loan summaries, the paged list and the
 * reader's active loans.
 */
final class LoanQueries {


    private static final String SUMMARY_SELECT =
            "SELECT l.id, l.reader_id, p.full_name, rd.card_number, l.copy_id, c.barcode, "
                    + "d.title, l.borrow_date, l.due_date, l.return_date, l.status "
                    + "FROM loan l "
                    + "JOIN person p ON p.id = l.reader_id "
                    + "JOIN reader_detail rd ON rd.person_id = l.reader_id "
                    + "JOIN document_copy c ON c.id = l.copy_id "
                    + "JOIN document_item d ON d.id = c.document_id";

    private static final String COUNT_LOANS = "SELECT COUNT(*) FROM loan";

    private static final String COUNT_BY_STATUS = "SELECT COUNT(*) FROM loan WHERE status = ?";

    private static final String FIND = SUMMARY_SELECT + " WHERE l.id = ?";

    private static final String PAGE_ALL = SUMMARY_SELECT
            + " ORDER BY l.borrow_date DESC, l.id DESC LIMIT ? OFFSET ?";

    private static final String PAGE_BY_STATUS = SUMMARY_SELECT
            + " WHERE l.status = ? ORDER BY l.borrow_date DESC, l.id DESC LIMIT ? OFFSET ?";

    private static final String ACTIVE_BY_READER =
            SUMMARY_SELECT + " WHERE l.reader_id = ? "
                    + "AND l.status IN ('BORROWED','OVERDUE','PENDING_INSPECTION') "
                    + "ORDER BY l.due_date, l.id";

    private LoanQueries() {
    }

    /**
     * Reads one loan with reader and copy details.
     *
     * @param connection connection to use
     * @param loanId     loan primary key
     * @return the loan, or empty when it does not exist
     * @throws SQLException when the query fails
     */
    static Optional<LoanSummary> find(Connection connection, String loanId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(FIND)) {
            statement.setString(1, loanId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapSummary(resultSet)) : Optional.empty();
            }
        }
    }

    /**
     * One page of loans, optionally filtered by status.
     *
     * @param connection connection to use
     * @param status     status filter, may be {@code null}
     * @param pageNumber 1-based page number
     * @param pageSize   page size
     * @return page of loans
     * @throws SQLException when a query fails
     */
    static Page<LoanSummary> page(Connection connection, LoanStatus status, int pageNumber,
                                  int pageSize) throws SQLException {
        long offset = (long) (pageNumber - 1) * pageSize;
        long total = count(connection, status);
        List<LoanSummary> loans = status == null
                ? readPage(connection, pageSize, offset)
                : readPageByStatus(connection, status, pageSize, offset);
        return new Page<>(loans, pageNumber, pageSize, total);
    }

    /**
     * Loans the reader still has out, including pending inspections.
     *
     * @param connection connection to use
     * @param readerId   reader primary key
     * @return active loans ordered by due date
     * @throws SQLException when the query fails
     */
    static List<LoanSummary> activeByReader(Connection connection, String readerId)
            throws SQLException {
        List<LoanSummary> loans = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(ACTIVE_BY_READER)) {
            statement.setString(1, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    loans.add(mapSummary(resultSet));
                }
            }
        }
        return loans;
    }

    private static long count(Connection connection, LoanStatus status) throws SQLException {
        if (status == null) {
            try (PreparedStatement statement = connection.prepareStatement(COUNT_LOANS);
                 ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : 0L;
            }
        }
        try (PreparedStatement statement = connection.prepareStatement(COUNT_BY_STATUS)) {
            statement.setString(1, status.name());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : 0L;
            }
        }
    }

    private static List<LoanSummary> readPage(Connection connection, int size, long offset)
            throws SQLException {
        List<LoanSummary> loans = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(PAGE_ALL)) {
            statement.setInt(1, size);
            statement.setLong(2, offset);
            appendRows(statement, loans);
        }
        return loans;
    }

    private static List<LoanSummary> readPageByStatus(Connection connection, LoanStatus status,
                                                      int size, long offset) throws SQLException {
        List<LoanSummary> loans = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(PAGE_BY_STATUS)) {
            statement.setString(1, status.name());
            statement.setInt(2, size);
            statement.setLong(3, offset);
            appendRows(statement, loans);
        }
        return loans;
    }

    private static void appendRows(PreparedStatement statement, List<LoanSummary> loans)
            throws SQLException {
        try (ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                loans.add(mapSummary(resultSet));
            }
        }
    }

    private static LoanSummary mapSummary(ResultSet resultSet) throws SQLException {
        return new LoanSummary(
                resultSet.getString("id"),
                resultSet.getString("reader_id"),
                resultSet.getString("full_name"),
                resultSet.getString("card_number"),
                resultSet.getString("copy_id"),
                resultSet.getString("barcode"),
                resultSet.getString("title"),
                resultSet.getObject("borrow_date", LocalDate.class),
                resultSet.getObject("due_date", LocalDate.class),
                resultSet.getObject("return_date", LocalDate.class),
                LoanStatus.valueOf(resultSet.getString("status")));
    }

    static long countBy(Connection connection, String sql, String value) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, value);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : 0L;
            }
        }
    }
}
