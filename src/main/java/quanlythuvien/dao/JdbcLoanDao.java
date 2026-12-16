package quanlythuvien.dao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.model.CopyStatus;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.LoanSummary;
import quanlythuvien.model.Page;
import quanlythuvien.model.Role;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
    private static final String OVERDUE_FAILED = "Không cập nhật được phiếu quá hạn";

    private static final String LOCK_COPY =
            "SELECT c.id, c.document_id, c.status, lp.loan_days, lp.max_renewals "
                    + "FROM document_copy c "
                    + "JOIN document_item d ON d.id = c.document_id "
                    + "JOIN loan_policy lp ON lp.id = d.loan_policy_id "
                    + "WHERE c.id = ? FOR UPDATE";

    private static final String LOCK_READER =
            "SELECT person_id FROM reader_detail WHERE person_id = ? FOR UPDATE";

    private static final String PROMOTE_COPY =
            "UPDATE document_copy SET status = 'AVAILABLE' WHERE id = ?";

    private static final String INSERT_LOAN =
            "INSERT INTO loan (id, copy_id, reader_id, borrow_date, due_date, status) "
                    + "VALUES (?, ?, ?, ?, ?, 'BORROWED')";

    private static final String LOCK_LOAN =
            "SELECT id, copy_id, status, return_requested_at FROM loan WHERE id = ? FOR UPDATE";

    private static final String MARK_PENDING =
            "UPDATE loan SET status = 'PENDING_INSPECTION', return_requested_at = ? WHERE id = ?";

    private static final String CLOSE_LOAN =
            "UPDATE loan SET status = ?, return_date = ?, inspected_by = ?, "
                    + "inspected_at = ? WHERE id = ?";

    private static final String SET_COPY_STATUS =
            "UPDATE document_copy SET status = ? WHERE id = ?";

    private static final String LOCK_RENEWAL =
            "SELECT l.id, l.reader_id, l.copy_id, l.due_date, l.status, l.renew_count, "
                    + "lp.loan_days, lp.max_renewals "
                    + "FROM loan l "
                    + "JOIN document_copy c ON c.id = l.copy_id "
                    + "JOIN document_item d ON d.id = c.document_id "
                    + "JOIN loan_policy lp ON lp.id = d.loan_policy_id "
                    + "WHERE l.id = ? FOR UPDATE";

    private static final String COPY_DOCUMENT =
            "SELECT document_id FROM document_copy WHERE id = ?";

    private static final String COUNT_UNPAID_FINES =
            "SELECT COUNT(*) FROM fine_record f JOIN loan l ON l.id = f.loan_id "
                    + "WHERE l.reader_id = ? AND f.paid = FALSE AND f.waived_by IS NULL";

    private static final String COUNT_PENDING_RESERVATIONS =
            "SELECT COUNT(*) FROM reservation WHERE document_id = ? AND status = 'PENDING'";

    private static final String EXTEND_LOAN =
            "UPDATE loan SET due_date = ?, renew_count = renew_count + 1 WHERE id = ?";

    private static final String ACTOR_ROLE = "SELECT `role` FROM person WHERE id = ?";

    private static final String MARK_OVERDUE =
            "UPDATE loan SET status = 'OVERDUE' WHERE status = 'BORROWED' AND due_date < CURDATE()";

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
                        CopyStatus.valueOf(resultSet.getString("status")),
                        resultSet.getInt("loan_days"),
                        resultSet.getInt("max_renewals")));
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
                        LoanStatus.valueOf(resultSet.getString("status")),
                        resultSet.getObject("return_requested_at", LocalDateTime.class)));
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
        setCopyStatus(connection, inspection.copyId(), inspection.copyStatus());
    }

    @Override
    public Optional<RenewalSnapshot> lockForRenew(Connection connection, String loanId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_RENEWAL)) {
            statement.setString(1, loanId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(new RenewalSnapshot(
                        resultSet.getString("id"),
                        resultSet.getString("reader_id"),
                        resultSet.getString("copy_id"),
                        resultSet.getObject("due_date", LocalDate.class),
                        LoanStatus.valueOf(resultSet.getString("status")),
                        resultSet.getInt("renew_count"),
                        resultSet.getInt("loan_days"),
                        resultSet.getInt("max_renewals")));
            }
        }
    }

    @Override
    public Optional<String> documentOfCopy(Connection connection, String copyId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(COPY_DOCUMENT)) {
            statement.setString(1, copyId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? Optional.of(resultSet.getString("document_id"))
                        : Optional.empty();
            }
        }
    }

    @Override
    public long countUnpaidFines(Connection connection, String readerId) throws SQLException {
        return countBy(connection, COUNT_UNPAID_FINES, readerId);
    }

    @Override
    public long countPendingReservations(Connection connection, String documentId)
            throws SQLException {
        return countBy(connection, COUNT_PENDING_RESERVATIONS, documentId);
    }

    @Override
    public void extend(Connection connection, String loanId, LocalDate dueDate)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(EXTEND_LOAN)) {
            statement.setObject(1, dueDate);
            statement.setString(2, loanId);
            statement.executeUpdate();
        }
    }

    @Override
    public Optional<Role> actorRole(Connection connection, String personId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(ACTOR_ROLE)) {
            statement.setString(1, personId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? Optional.of(Role.valueOf(resultSet.getString("role")))
                        : Optional.empty();
            }
        }
    }

    @Override
    public Optional<LoanSummary> find(String loanId) {
        if (loanId == null || loanId.isBlank()) {
            return Optional.empty();
        }
        try (Connection connection = connectionProvider.getConnection()) {
            return LoanQueries.find(connection, loanId.trim());
        } catch (SQLException e) {
            throw new DataAccessException(LOOKUP_FAILED, e);
        }
    }

    @Override
    public Page<LoanSummary> page(LoanStatus status, int page, int size) {
        int pageNumber = Math.max(page, 1);
        int pageSize = Math.max(size, 1);
        try (Connection connection = connectionProvider.getConnection()) {
            return LoanQueries.page(connection, status, pageNumber, pageSize);
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
    }

    @Override
    public List<LoanSummary> activeByReader(String readerId) {
        if (readerId == null || readerId.isBlank()) {
            return List.of();
        }
        try (Connection connection = connectionProvider.getConnection()) {
            return LoanQueries.activeByReader(connection, readerId.trim());
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
    }

    @Override
    public int markOverdue() {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(MARK_OVERDUE)) {
            return statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(OVERDUE_FAILED, e);
        }
    }

    private static long countBy(Connection connection, String sql, String value)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, value);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : 0L;
            }
        }
    }

    private static void closeLoan(Connection connection, Inspection inspection)
            throws SQLException {
        LoanStatus target = inspection.copyStatus() == CopyStatus.LOST
                ? LoanStatus.LOST : LoanStatus.RETURNED;
        try (PreparedStatement statement = connection.prepareStatement(CLOSE_LOAN)) {
            statement.setString(1, target.name());
            statement.setObject(2, inspection.returnDate());
            statement.setString(3, inspection.inspectorId());
            statement.setObject(4, inspection.inspectedAt());
            statement.setString(5, inspection.loanId());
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
