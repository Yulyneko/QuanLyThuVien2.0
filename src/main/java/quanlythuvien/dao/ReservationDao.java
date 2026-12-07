package quanlythuvien.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

/**
 * Reservation reads and writes that participate in a caller-owned transaction.
 * <p>
 * Methods take the connection so checkout can lock the hold and fulfil it in
 * the same transaction as the loan insert. Reads outside a transaction belong
 * to the reservation screens added in a later task.
 * </p>
 */
public interface ReservationDao {

    /**
     * Locks the oldest pending hold for a reader on a document.
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @param readerId   reader primary key
     * @return reservation id, or empty when there is no pending hold
     * @throws SQLException when the query fails
     */
    Optional<String> findPendingId(Connection connection, String documentId, String readerId)
            throws SQLException;

    /**
     * Marks a pending hold as fulfilled.
     *
     * @param connection    transaction connection
     * @param reservationId reservation primary key
     * @throws SQLException when the update fails
     */
    void fulfill(Connection connection, String reservationId) throws SQLException;

    /**
     * Marks a pending hold as cancelled.
     *
     * @param connection    transaction connection
     * @param reservationId reservation primary key
     * @throws SQLException when the update fails
     */
    void cancel(Connection connection, String reservationId) throws SQLException;
}
