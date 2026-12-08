package quanlythuvien.dao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.model.CopyStatus;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.LoanSummary;
import quanlythuvien.model.Page;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC implementation of {@link LoanDao}.
 * <p>
 * Checkout locks the copy row, follows the reservation, promotes a reserved
 * copy back to {@code AVAILABLE} and inserts the loan on one connection. The
 * schema triggers {@code trg_qr_checkout}, {@code trg_qr_checkout_sync} and
 * {@code trg_copy_state_guard} remain the last line of defence.
 * </p>
 */
public final class JdbcLoanDao implements LoanDao {

    private static final Logger log = LoggerFactory.getLogger(JdbcLoanDao.class);

    private static final String TRANSACTION_FAILED = "Không hoàn tất được giao dịch mượn trả";
    private static final String READ_FAILED = "Không đọc được danh sách phiếu mượn";
    private static final String LOOKUP_FAILED = "Không đọc được phiếu mượn";

    private static final String LOCK_COPY =
            "SELECT id, document_id, status FROM document_copy WHERE id = ? FOR UPDATE";

    private static final String LOCK_READER =
            "SELECT person_id FROM reader_detail WHERE person_id = ? FOR UPDATE";

    private static final String PROMOTE_COPY =
            "UPDATE document_copy SET status = 'AVAILABLE' WHERE id = ?";

    private static final String INSERT_LOAN =
            "INSERT INTO loan (id, copy_id, reader_id, borrow_date, due_date, status) "
                    + "VALUES (?, ?, ?, ?, ?, 'BORROWED')";

    private static final String LOCK_LOAN =
            "SELECT id, copy_id, status FROM loan WHERE id = ? FOR UPDATE";

    private static final String MARK_PENDING =
            "UPDATE loan SET status = 'PENDING_INSPECTION', return_requested_at = ? WHERE id = ?";

    private static final String CLOSE_LOAN =
            "UPDATE loan SET status = 'RETURNED', return_date = ?, inspected_by = ?, "
                    + "inspected_at = ? WHERE id = ?";

    private static final String SET_COPY_STATUS =
            "UPDATE document_copy SET status = ? WHERE id = ?";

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

    private static final String PAGE_ALL = SUMMARY_SELECT
            + " ORDER BY l.borrow_date DESC, l.id DESC LIMIT ? OFFSET ?";

    private static final String PAGE_BY_STATUS = SUMMARY_SELECT
            + " WHERE l.status = ? ORDER BY l.borrow_date DESC, l.id DESC LIMIT ? OFFSET ?";

    private static final String ACTIVE_BY_READER =
            SUMMARY_SELECT + " WHERE l.reader_id = ? "
                    + "AND l.status IN ('BORROWED','OVERDUE','PENDING_INSPECTION') "
                    + "ORDER BY l.due_date, l.id";

    private final ConnectionProvider connectionProvider;
    private final ReservationDao reservationDao;

    /**
     * Creates the DAO.
     *
     * @param connectionProvider source of pooled connections
     * @param reservationDao     reservation operations sharing the transaction
     */
    public JdbcLoanDao(ConnectionProvider connectionProvider, ReservationDao reservationDao) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
        this.reservationDao = Objects.requireNonNull(reservationDao, "reservationDao");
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
                    rollback(connection, e);
                    rolledBack = true;
                    throw new DataAccessException(TRANSACTION_FAILED, e);
                } catch (RuntimeException e) {
                    rollback(connection, e);
                    rolledBack = true;
                    throw e;
                }
            } finally {
                if (!committed && !rolledBack) {
                    rollbackQuietly(connection);
                }
                resetAutoCommit(connection);
            }
        } catch (SQLException e) {
            throw new DataAccessException(TRANSACTION_FAILED, e);
        }
    }

    @Override
    public Optional<CopySnapshot> lockCopy(Connection connection, String copyId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_COPY)) {
            statement.setString(1, copyId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(new CopySnapshot(
                        resultSet.getString("id"),
                        resultSet.getString("document_id"),
                        CopyStatus.valueOf(resultSet.getString("status"))));
            }
        }
    }

    @Override
    public Optional<String> lockReader(Connection connection, String readerId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_READER)) {
            statement.setString(1, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? Optional.of(resultSet.getString("person_id"))
                        : Optional.empty();
            }
        }
    }

    @Override
    public Optional<String> findPendingReservation(Connection connection, String documentId,
                                                   String readerId, LocalDateTime now)
            throws SQLException {
        return reservationDao.findPendingId(connection, documentId, readerId, now);
    }

    @Override
    public void promoteToAvailable(Connection connection, String copyId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(PROMOTE_COPY)) {
            statement.setString(1, copyId);
            statement.executeUpdate();
        }
    }

    @Override
    public void fulfillReservation(Connection connection, String reservationId)
            throws SQLException {
        reservationDao.fulfill(connection, reservationId);
    }

    @Override
    public String insert(Connection connection, String readerId, String copyId,
                         LocalDate borrowDate, LocalDate dueDate) throws SQLException {
        String loanId = GeneratedIds.loanId();
        try (PreparedStatement statement = connection.prepareStatement(INSERT_LOAN)) {
            statement.setString(1, loanId);
            statement.setString(2, copyId);
            statement.setString(3, readerId);
            statement.setObject(4, borrowDate);
            statement.setObject(5, dueDate);
            statement.executeUpdate();
        }
        return loanId;
    }

    @Override
    public Optional<LoanSnapshot> lockLoan(Connection connection, String loanId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_LOAN)) {
            statement.setString(1, loanId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(new LoanSnapshot(
                        resultSet.getString("id"),
                        resultSet.getString("copy_id"),
                        LoanStatus.valueOf(resultSet.getString("status"))));
            }
        }
    }

    @Override
    public void markPendingInspection(Connection connection, String loanId,
                                      LocalDateTime requestedAt) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(MARK_PENDING)) {
            statement.setObject(1, requestedAt);
            statement.setString(2, loanId);
            statement.executeUpdate();
        }
    }

    @Override
    public void completeInspection(Connection connection, Inspection inspection)
            throws SQLException {
        closeLoan(connection, inspection);
        setCopyStatus(connection, inspection.copyId(),
                inspection.damaged() ? CopyStatus.DAMAGED : CopyStatus.AVAILABLE);
    }

    @Override
    public Optional<LoanSummary> find(String loanId) {
        if (loanId == null || loanId.isBlank()) {
            return Optional.empty();
        }
        String sql = SUMMARY_SELECT + " WHERE l.id = ?";
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, loanId.trim());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapSummary(resultSet)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException(LOOKUP_FAILED, e);
        }
    }

    @Override
    public Page<LoanSummary> page(LoanStatus status, int page, int size) {
        int pageNumber = Math.max(page, 1);
        int pageSize = Math.max(size, 1);
        long offset = (long) (pageNumber - 1) * pageSize;
        try (Connection connection = connectionProvider.getConnection()) {
            long total = countLoans(connection, status);
            List<LoanSummary> loans = status == null
                    ? readPage(connection, pageSize, offset)
                    : readPageByStatus(connection, status, pageSize, offset);
            return new Page<>(loans, pageNumber, pageSize, total);
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
    }

    @Override
    public List<LoanSummary> activeByReader(String readerId) {
        List<LoanSummary> loans = new ArrayList<>();
        if (readerId == null || readerId.isBlank()) {
            return loans;
        }
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(ACTIVE_BY_READER)) {
            statement.setString(1, readerId.trim());
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    loans.add(mapSummary(resultSet));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
        return loans;
    }

    private static long countLoans(Connection connection, LoanStatus status) throws SQLException {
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

    private static void closeLoan(Connection connection, Inspection inspection)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(CLOSE_LOAN)) {
            statement.setObject(1, inspection.returnDate());
            statement.setString(2, inspection.inspectorId());
            statement.setObject(3, inspection.inspectedAt());
            statement.setString(4, inspection.loanId());
            statement.executeUpdate();
        }
    }

    private static void setCopyStatus(Connection connection, String copyId, CopyStatus status)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SET_COPY_STATUS)) {
            statement.setString(1, status.name());
            statement.setString(2, copyId);
            statement.executeUpdate();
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

    private static void rollback(Connection connection, Throwable failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
            log.warn("Rollback failed during a loan transaction", rollbackFailure);
        }
    }

    private static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException e) {
            log.warn("Could not roll back an unfinished loan transaction", e);
        }
    }

    private static void resetAutoCommit(Connection connection) {
        try {
            connection.setAutoCommit(true);
        } catch (SQLException e) {
            log.warn("Could not restore auto-commit after a loan transaction", e);
        }
    }
}
