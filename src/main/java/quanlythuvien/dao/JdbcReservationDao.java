package quanlythuvien.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/**
 * JDBC reservation writes used by checkout.
 */
public final class JdbcReservationDao implements ReservationDao {

    private static final String FIND_PENDING =
            "SELECT id FROM reservation "
                    + "WHERE document_id = ? AND reader_id = ? AND status = 'PENDING' "
                    + "ORDER BY reservation_date LIMIT 1 FOR UPDATE";

    private static final String FULFILL =
            "UPDATE reservation SET status = 'FULFILLED' WHERE id = ? AND status = 'PENDING'";

    private static final String CANCEL =
            "UPDATE reservation SET status = 'CANCELLED' WHERE id = ? AND status = 'PENDING'";

    @Override
    public Optional<String> findPendingId(Connection connection, String documentId, String readerId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(FIND_PENDING)) {
            statement.setString(1, documentId);
            statement.setString(2, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(resultSet.getString(1)) : Optional.empty();
            }
        }
    }

    @Override
    public void fulfill(Connection connection, String reservationId) throws SQLException {
        updateStatus(connection, FULFILL, reservationId);
    }

    @Override
    public void cancel(Connection connection, String reservationId) throws SQLException {
        updateStatus(connection, CANCEL, reservationId);
    }

    private static void updateStatus(Connection connection, String sql, String reservationId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, reservationId);
            statement.executeUpdate();
        }
    }
}
