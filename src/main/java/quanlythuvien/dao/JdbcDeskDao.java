package quanlythuvien.dao;

import quanlythuvien.model.ReservationStatus;
import quanlythuvien.model.ReservationSummary;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC implementation of {@link DeskDao}.
 * <p>
 * Reservation locking and handover copy selection share the loan
 * transaction runner inherited from {@link JdbcLoanDao}.
 * </p>
 */
public class JdbcDeskDao extends JdbcLoanDao implements DeskDao {

    private static final String DOCUMENT_OF_RESERVATION =
            "SELECT document_id FROM reservation WHERE id = ?";

    private static final String LOCK_RESERVATION =
            "SELECT id, reader_id, document_id, status, hold_expires_at "
                    + "FROM reservation WHERE id = ? FOR UPDATE";

    private static final String EARLIEST_PENDING_RESERVATION =
            "SELECT id FROM reservation WHERE document_id = ? AND status = 'PENDING' "
                    + "ORDER BY reservation_date, id LIMIT 1 FOR UPDATE";

    private static final String FIND_RESERVED_COPY =
            "SELECT id FROM document_copy "
                    + "WHERE document_id = ? AND status = 'RESERVED' ORDER BY id LIMIT 1 FOR UPDATE";

    private static final String FIND_AVAILABLE_COPY =
            "SELECT id FROM document_copy "
                    + "WHERE document_id = ? AND status = 'AVAILABLE' ORDER BY id LIMIT 1 FOR UPDATE";

    private final ReservationDao reservations;

    /**
     * Creates the desk DAO.
     *
     * @param connectionProvider source of pooled connections
     * @param reservationDao     reservation operations sharing the transaction
     */
    public JdbcDeskDao(ConnectionProvider connectionProvider, ReservationDao reservationDao) {
        super(connectionProvider, reservationDao);
        this.reservations = Objects.requireNonNull(reservationDao, "reservationDao");
    }

    @Override
    public Optional<String> documentOfReservation(Connection connection, String reservationId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(DOCUMENT_OF_RESERVATION)) {
            statement.setString(1, reservationId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(resultSet.getString(1)) : Optional.empty();
            }
        }
    }

    @Override
    public Optional<ReservedReservation> lockReservation(Connection connection, String reservationId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_RESERVATION)) {
            statement.setString(1, reservationId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(new ReservedReservation(
                        resultSet.getString("id"),
                        resultSet.getString("reader_id"),
                        resultSet.getString("document_id"),
                        ReservationStatus.valueOf(resultSet.getString("status")),
                        resultSet.getObject("hold_expires_at", LocalDateTime.class)));
            }
        }
    }

    @Override
    public Optional<String> earliestPendingReservation(Connection connection, String documentId)
            throws SQLException {
        return firstCopy(connection, EARLIEST_PENDING_RESERVATION, documentId);
    }

    @Override
    public Optional<String> findCopyForHandover(Connection connection, String documentId,
                                                boolean hasHold) throws SQLException {
        if (hasHold) {
            Optional<String> reserved = firstCopy(connection, FIND_RESERVED_COPY, documentId);
            if (reserved.isPresent()) {
                return reserved;
            }
        }
        return firstCopy(connection, FIND_AVAILABLE_COPY, documentId);
    }

    @Override
    public List<ReservationSummary> pendingReservations(String readerId) {
        return reservations.byReader(readerId).stream()
                .filter(reservation -> reservation.status() == ReservationStatus.PENDING)
                .sorted((left, right) -> left.reservationDate().compareTo(right.reservationDate()))
                .toList();
    }

    private static Optional<String> firstCopy(Connection connection, String sql, String documentId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(resultSet.getString(1)) : Optional.empty();
            }
        }
    }
}
