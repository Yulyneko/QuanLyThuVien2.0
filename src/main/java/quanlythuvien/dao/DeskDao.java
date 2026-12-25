package quanlythuvien.dao;

import quanlythuvien.model.ReservationStatus;
import quanlythuvien.model.ReservationSummary;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Desk-specific loan writes and reads on top of {@link LoanDao}.
 * <p>
 * The desk locks and fulfils reservations on the same connection and
 * transaction runner as the loan writes.
 * </p>
 */
public interface DeskDao extends LoanDao {

    /**
     * Reads the document of a reservation without locking it, so the desk can
     * lock every touched document before the reader and reservation rows.
     *
     * @param connection    transaction connection
     * @param reservationId reservation primary key
     * @return document id, or empty when the reservation does not exist
     * @throws SQLException when the query fails
     */
    Optional<String> documentOfReservation(Connection connection, String reservationId)
            throws SQLException;

    /**
     * Locks a reservation row for the handover at the desk.
     *
     * @param connection    transaction connection
     * @param reservationId reservation primary key
     * @return the locked reservation, or empty when it does not exist
     * @throws SQLException when the query fails
     */
    Optional<ReservedReservation> lockReservation(Connection connection, String reservationId)
            throws SQLException;

    /**
     * Finds and locks the earliest pending reservation of a document, ordered
     * by reservation time then id, so the desk hands copies to the queue head
     * first.
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @return earliest pending reservation id, or empty when none is pending
     * @throws SQLException when the query fails
     */
    Optional<String> earliestPendingReservation(Connection connection, String documentId)
            throws SQLException;

    /**
     * Picks a copy the desk may hand to the reader for a reserved document.
     * <p>
     * A reader with a live hold gets the {@code RESERVED} copy first and an
     * {@code AVAILABLE} copy second. A reader still waiting in the queue
     * ({@code hasHold} false) must never take a copy held for someone else.
     * </p>
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @param hasHold    true when the reservation owns a live hold
     * @return copy id, or empty when no handover copy exists
     * @throws SQLException when the query fails
     */
    Optional<String> findCopyForHandover(Connection connection, String documentId, boolean hasHold)
            throws SQLException;

    /**
     * Pending reservations of one reader, oldest first.
     *
     * @param readerId reader primary key
     * @return pending reservations
     */
    List<ReservationSummary> pendingReservations(String readerId);

    /**
     * Reservation row locked for the desk handover.
     *
     * @param reservationId reservation primary key
     * @param readerId      reserving reader
     * @param documentId    reserved document
     * @param status        current reservation status
     * @param holdExpiresAt hold deadline, {@code null} while waiting in queue
     */
    record ReservedReservation(String reservationId, String readerId, String documentId,
                               ReservationStatus status, LocalDateTime holdExpiresAt) {
    }
}
