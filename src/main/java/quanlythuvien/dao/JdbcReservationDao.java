package quanlythuvien.dao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.model.Page;
import quanlythuvien.model.ReservationStatus;
import quanlythuvien.model.ReservationSummary;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC reservation store: queue placement, cancellation and the 72-hour hold
 * sweep. Transactions are owned by the caller through {@link #inTransaction}.
 */
public final class JdbcReservationDao implements ReservationDao {

    private static final Logger log = LoggerFactory.getLogger(JdbcReservationDao.class);

    private static final String TRANSACTION_FAILED = "Không hoàn tất được giao dịch đặt trước";
    private static final String READ_FAILED = "Không đọc được danh sách đặt trước";

    private static final String FIND_PENDING =
            "SELECT id FROM reservation "
                    + "WHERE document_id = ? AND reader_id = ? AND status = 'PENDING' "
                    + "AND hold_expires_at IS NOT NULL AND hold_expires_at > ? "
                    + "ORDER BY reservation_date LIMIT 1 FOR UPDATE";

    private static final String LOCK_BY_ID =
            "SELECT id, reader_id, document_id, status FROM reservation WHERE id = ? FOR UPDATE";

    private static final String LOCK_DOCUMENT =
            "SELECT doc_type FROM document_item WHERE id = ? FOR UPDATE";

    private static final String LOCK_READER =
            "SELECT active FROM reader_detail WHERE person_id = ? FOR UPDATE";

    private static final String COUNT_AVAILABLE =
            "SELECT COUNT(*) FROM document_copy "
                    + "WHERE document_id = ? AND status = 'AVAILABLE'";

    private static final String COUNT_PENDING =
            "SELECT COUNT(*) FROM reservation "
                    + "WHERE reader_id = ? AND document_id = ? AND status = 'PENDING'";

    private static final String INSERT =
            "INSERT INTO reservation "
                    + "(id, reader_id, document_id, reservation_date, hold_expires_at, status) "
                    + "VALUES (?, ?, ?, ?, NULL, 'PENDING')";

    private static final String FULFILL =
            "UPDATE reservation SET status = 'FULFILLED' WHERE id = ? AND status = 'PENDING'";

    private static final String CANCEL =
            "UPDATE reservation SET status = 'CANCELLED' WHERE id = ? AND status = 'PENDING'";

    private static final String FIND_ROLE = "SELECT role FROM person WHERE id = ?";

    private static final String CALL_EXPIRE = "CALL sp_expire_reservation_holds(?)";

    private static final String RELEASE_RESERVED_COPIES =
            "UPDATE document_copy c SET c.status = 'AVAILABLE' "
                    + "WHERE c.document_id = ? AND c.status = 'RESERVED' "
                    + "AND NOT EXISTS (SELECT 1 FROM reservation r "
                    + "WHERE r.document_id = c.document_id AND r.status = 'PENDING')";

    private static final String OLDEST_OPEN_HOLD =
            "SELECT r.id FROM reservation r "
                    + "WHERE r.status = 'PENDING' AND r.hold_expires_at IS NULL "
                    + "AND EXISTS (SELECT 1 FROM document_copy c "
                    + "WHERE c.document_id = r.document_id "
                    + "AND c.status IN ('AVAILABLE', 'RESERVED')) "
                    + "AND NOT EXISTS (SELECT 1 FROM reservation h "
                    + "WHERE h.document_id = r.document_id AND h.status = 'PENDING' "
                    + "AND h.hold_expires_at IS NOT NULL) "
                    + "AND NOT EXISTS (SELECT 1 FROM reservation e "
                    + "WHERE e.document_id = r.document_id AND e.status = 'PENDING' "
                    + "AND e.hold_expires_at IS NULL "
                    + "AND (e.reservation_date < r.reservation_date "
                    + "OR (e.reservation_date = r.reservation_date AND e.id < r.id)))";

    private static final String ASSIGN_HOLD =
            "UPDATE reservation SET hold_expires_at = ? "
                    + "WHERE id = ? AND status = 'PENDING' AND hold_expires_at IS NULL";

    private static final String EXPIRE_DUE =
            "UPDATE reservation SET status = 'EXPIRED' WHERE status = 'PENDING' "
                    + "AND hold_expires_at IS NOT NULL AND hold_expires_at <= ?";

    private static final String SUMMARY_SELECT =
            "SELECT r.id, r.reader_id, p.full_name, rd.card_number, r.document_id, d.title, "
                    + "r.reservation_date, r.hold_expires_at, r.status "
                    + "FROM reservation r "
                    + "JOIN person p ON p.id = r.reader_id "
                    + "JOIN reader_detail rd ON rd.person_id = r.reader_id "
                    + "JOIN document_item d ON d.id = r.document_id";

    private static final String BY_READER =
            SUMMARY_SELECT + " WHERE r.reader_id = ? "
                    + "ORDER BY r.reservation_date DESC, r.id DESC";

    private static final String COUNT_ALL = "SELECT COUNT(*) FROM reservation";

    private static final String COUNT_BY_STATUS =
            "SELECT COUNT(*) FROM reservation WHERE status = ?";

    private static final String PAGE_ALL = SUMMARY_SELECT
            + " ORDER BY r.reservation_date DESC, r.id DESC LIMIT ? OFFSET ?";

    private static final String PAGE_BY_STATUS = SUMMARY_SELECT
            + " WHERE r.status = ? ORDER BY r.reservation_date DESC, r.id DESC LIMIT ? OFFSET ?";

    private final ConnectionProvider connectionProvider;

    /**
     * @param connectionProvider source of pooled connections
     */
    public JdbcReservationDao(ConnectionProvider connectionProvider) {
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
                    rollback(connection, e);
                    rolledBack = true;
                    throw new DataAccessException(TRANSACTION_FAILED, e);
                } catch (RuntimeException e) {
                    rollback(connection, e);
                    rolledBack = true;
                    throw e;
                }
            } finally {
                finish(connection, committed, rolledBack);
            }
        } catch (SQLException e) {
            throw new DataAccessException(TRANSACTION_FAILED, e);
        }
    }

    @Override
    public Optional<String> findPendingId(Connection connection, String documentId,
                                          String readerId, LocalDateTime now) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(FIND_PENDING)) {
            statement.setString(1, documentId);
            statement.setString(2, readerId);
            statement.setObject(3, now);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(resultSet.getString(1)) : Optional.empty();
            }
        }
    }

    @Override
    public Optional<ReservationSnapshot> lockById(Connection connection, String reservationId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_BY_ID)) {
            statement.setString(1, reservationId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(new ReservationSnapshot(
                        resultSet.getString("id"),
                        resultSet.getString("reader_id"),
                        resultSet.getString("document_id"),
                        ReservationStatus.valueOf(resultSet.getString("status"))));
            }
        }
    }

    @Override
    public Optional<String> lockDocument(Connection connection, String documentId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_DOCUMENT)) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? Optional.of(resultSet.getString("doc_type"))
                        : Optional.empty();
            }
        }
    }

    @Override
    public Optional<Boolean> lockReaderActive(Connection connection, String readerId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_READER)) {
            statement.setString(1, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? Optional.of(resultSet.getBoolean("active"))
                        : Optional.empty();
            }
        }
    }

    @Override
    public int countAvailableCopies(Connection connection, String documentId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(COUNT_AVAILABLE)) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        }
    }

    @Override
    public boolean hasPending(Connection connection, String readerId, String documentId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(COUNT_PENDING)) {
            statement.setString(1, readerId);
            statement.setString(2, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getInt(1) > 0;
            }
        }
    }

    @Override
    public String insert(Connection connection, String readerId, String documentId,
                         LocalDateTime reservationDate) throws SQLException {
        String reservationId = GeneratedIds.reservationId();
        try (PreparedStatement statement = connection.prepareStatement(INSERT)) {
            statement.setString(1, reservationId);
            statement.setString(2, readerId);
            statement.setString(3, documentId);
            statement.setObject(4, reservationDate);
            statement.executeUpdate();
        }
        return reservationId;
    }

    @Override
    public void fulfill(Connection connection, String reservationId) throws SQLException {
        updateStatus(connection, FULFILL, reservationId);
    }

    @Override
    public int cancel(Connection connection, String reservationId) throws SQLException {
        return updateStatus(connection, CANCEL, reservationId);
    }

    @Override
    public Optional<String> findRole(Connection connection, String personId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(FIND_ROLE)) {
            statement.setString(1, personId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(resultSet.getString(1)) : Optional.empty();
            }
        }
    }

    @Override
    public void expireProcedure(Connection connection, LocalDateTime now) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(CALL_EXPIRE)) {
            statement.setObject(1, now);
            statement.execute();
        }
    }

    @Override
    public int releaseReservedCopies(Connection connection, String documentId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(RELEASE_RESERVED_COPIES)) {
            statement.setString(1, documentId);
            return statement.executeUpdate();
        }
    }

    @Override
    public int assignHolds(Connection connection, LocalDateTime holdUntil) throws SQLException {
        int assigned = 0;
        List<String> candidates = new ArrayList<>();
        try (PreparedStatement select = connection.prepareStatement(OLDEST_OPEN_HOLD);
             ResultSet resultSet = select.executeQuery()) {
            while (resultSet.next()) {
                candidates.add(resultSet.getString(1));
            }
        }
        try (PreparedStatement statement = connection.prepareStatement(ASSIGN_HOLD)) {
            for (String reservationId : candidates) {
                statement.setObject(1, holdUntil);
                statement.setString(2, reservationId);
                assigned += statement.executeUpdate();
            }
        }
        return assigned;
    }

    @Override
    public int expireDue(Connection connection, LocalDateTime now) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(EXPIRE_DUE)) {
            statement.setObject(1, now);
            return statement.executeUpdate();
        }
    }

    @Override
    public List<ReservationSummary> byReader(String readerId) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(BY_READER)) {
            statement.setString(1, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return readRows(resultSet);
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
    }

    @Override
    public Page<ReservationSummary> page(ReservationStatus status, int page, int size) {
        int pageNumber = Math.max(page, 1);
        int pageSize = Math.max(size, 1);
        long offset = (long) (pageNumber - 1) * pageSize;
        try (Connection connection = connectionProvider.getConnection()) {
            long total = countReservations(connection, status);
            List<ReservationSummary> rows = readPage(connection, status, pageSize, offset);
            return new Page<>(rows, pageNumber, pageSize, total);
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
    }

    private static int updateStatus(Connection connection, String sql, String reservationId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, reservationId);
            return statement.executeUpdate();
        }
    }

    private static long countReservations(Connection connection, ReservationStatus status)
            throws SQLException {
        if (status == null) {
            try (PreparedStatement statement = connection.prepareStatement(COUNT_ALL);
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

    private static List<ReservationSummary> readPage(Connection connection, ReservationStatus status,
                                                     int size, long offset) throws SQLException {
        if (status == null) {
            try (PreparedStatement statement = connection.prepareStatement(PAGE_ALL)) {
                statement.setInt(1, size);
                statement.setLong(2, offset);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return readRows(resultSet);
                }
            }
        }
        try (PreparedStatement statement = connection.prepareStatement(PAGE_BY_STATUS)) {
            statement.setString(1, status.name());
            statement.setInt(2, size);
            statement.setLong(3, offset);
            try (ResultSet resultSet = statement.executeQuery()) {
                return readRows(resultSet);
            }
        }
    }

    private static List<ReservationSummary> readRows(ResultSet resultSet) throws SQLException {
        List<ReservationSummary> rows = new ArrayList<>();
        while (resultSet.next()) {
            rows.add(mapSummary(resultSet));
        }
        return rows;
    }

    private static ReservationSummary mapSummary(ResultSet resultSet) throws SQLException {
        return new ReservationSummary(
                resultSet.getString("id"),
                resultSet.getString("reader_id"),
                resultSet.getString("full_name"),
                resultSet.getString("card_number"),
                resultSet.getString("document_id"),
                resultSet.getString("title"),
                resultSet.getObject("reservation_date", LocalDateTime.class),
                resultSet.getObject("hold_expires_at", LocalDateTime.class),
                ReservationStatus.valueOf(resultSet.getString("status")));
    }

    private static void rollback(Connection connection, Throwable failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }

    private static void finish(Connection connection, boolean committed, boolean rolledBack) {
        if (!committed && !rolledBack) {
            try {
                connection.rollback();
            } catch (SQLException e) {
                log.debug("Rollback failed while another failure propagates", e);
            }
        }
        try {
            connection.setAutoCommit(true);
        } catch (SQLException e) {
            log.debug("Could not restore auto-commit on the pooled connection", e);
        }
    }
}
