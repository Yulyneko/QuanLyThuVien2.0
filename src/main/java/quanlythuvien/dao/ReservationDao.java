package quanlythuvien.dao;

import quanlythuvien.model.Page;
import quanlythuvien.model.ReservationStatus;
import quanlythuvien.model.ReservationSummary;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Reservation reads and writes.
 * <p>
 * State changes ({@link #place}, {@link #cancel}, {@link #expireHolds}) take a
 * caller-owned transaction so the document lock, the availability count, the
 * state change commit or roll back together. The schema procedure
 * {@code sp_expire_reservation_holds(p_now)} receives the caller clock as its
 * only time source, so the database sweep and the clock-aware reconciliation
 * statements below agree in tests and in production.
 * </p>
 */
public interface ReservationDao {

    /**
     * Runs work on one connection with auto-commit disabled.
     *
     * @param work statements to run
     * @param <T>  result type
     * @return the work result after commit
     * @throws DataAccessException when the connection or a statement fails
     */
    <T> T inTransaction(Work<T> work);

    /**
     * Locks the oldest pending hold for a reader on a document, ignoring holds
     * that already expired.
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @param readerId   reader primary key
     * @param now        caller clock; holds at or before it do not count
     * @return reservation id, or empty when there is no live hold
     * @throws SQLException when the query fails
     */
    Optional<String> findPendingId(Connection connection, String documentId, String readerId,
                                   LocalDateTime now) throws SQLException;

    /**
     * Locks one reservation row for a cancellation.
     *
     * @param connection    transaction connection
     * @param reservationId reservation primary key
     * @return the locked row, or empty when it does not exist
     * @throws SQLException when the query fails
     */
    Optional<ReservationSnapshot> lockById(Connection connection, String reservationId)
            throws SQLException;

    /**
     * Locks the document row so concurrent placements on one title serialize.
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @return the locked row's {@code doc_type}, or empty when it does not exist
     * @throws SQLException when the query fails
     */
    Optional<String> lockDocument(Connection connection, String documentId) throws SQLException;

    /**
     * Locks the reader's card row.
     *
     * @param connection transaction connection
     * @param readerId   reader primary key
     * @return the {@code active} flag, or empty when no card row exists
     * @throws SQLException when the query fails
     */
    Optional<Boolean> lockReaderActive(Connection connection, String readerId) throws SQLException;

    /**
     * Counts copies of the document that are currently {@code AVAILABLE}.
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @return available copy count
     * @throws SQLException when the query fails
     */
    int countAvailableCopies(Connection connection, String documentId) throws SQLException;

    /**
     * Tells whether the reader already has a pending reservation on the title.
     *
     * @param connection transaction connection
     * @param readerId   reader primary key
     * @param documentId document primary key
     * @return true when a {@code PENDING} row exists
     * @throws SQLException when the query fails
     */
    boolean hasPending(Connection connection, String readerId, String documentId)
            throws SQLException;

    /**
     * Inserts a {@code PENDING} reservation with no hold deadline; the hold is
     * assigned once a copy becomes available.
     *
     * @param connection      transaction connection
     * @param readerId        reader primary key
     * @param documentId      document primary key
     * @param reservationDate queue entry time from the service clock
     * @return the generated reservation id
     * @throws SQLException when the insert fails
     */
    String insert(Connection connection, String readerId, String documentId,
                  LocalDateTime reservationDate) throws SQLException;

    /**
     * Marks a pending hold as fulfilled.
     *
     * @param connection    transaction connection
     * @param reservationId reservation primary key
     * @throws SQLException when the update fails
     */
    void fulfill(Connection connection, String reservationId) throws SQLException;

    /**
     * Cancels a pending hold.
     *
     * @param connection    transaction connection
     * @param reservationId reservation primary key
     * @return rows changed: one when the hold was still pending
     * @throws SQLException when the update fails
     */
    int cancel(Connection connection, String reservationId) throws SQLException;

    /**
     * Reads the login role of a person so a librarian may cancel a reader's
     * hold.
     *
     * @param connection transaction connection
     * @param personId   person primary key
     * @return {@code READER}, {@code LIBRARIAN} or {@code ADMIN}, or empty when
     *         the person does not exist
     * @throws SQLException when the query fails
     */
    Optional<String> findRole(Connection connection, String personId) throws SQLException;

    /**
     * Calls {@code sp_expire_reservation_holds(p_now)} with the caller clock:
     * expires overdue holds, releases orphaned {@code RESERVED} copies and
     * assigns the next hold deadline from the same timestamp.
     *
     * @param connection transaction connection
     * @param now        caller clock
     * @throws SQLException when the procedure fails
     */
    void expireProcedure(Connection connection, LocalDateTime now) throws SQLException;

    /**
     * Moves {@code RESERVED} copies of a document back to {@code AVAILABLE}
     * once no pending reservation remains for that document.
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @return number of copies released
     * @throws SQLException when the update fails
     */
    int releaseReservedCopies(Connection connection, String documentId) throws SQLException;

    /**
     * Assigns a hold deadline to the oldest pending reservation of every
     * document that has an available copy, no live hold yet and no pending hold
     * already carrying a deadline. Rows that already have a deadline are left
     * untouched, and a document never receives a second hold.
     *
     * @param connection transaction connection
     * @param holdUntil  deadline written to each selected row
     * @return number of rows assigned
     * @throws SQLException when the query fails
     */
    int assignHolds(Connection connection, LocalDateTime holdUntil) throws SQLException;

    /**
     * Sets {@code EXPIRED} for pending holds whose deadline passed at the caller
     * clock.
     *
     * @param connection transaction connection
     * @param now        caller clock
     * @return number of rows expired
     * @throws SQLException when the update fails
     */
    int expireDue(Connection connection, LocalDateTime now) throws SQLException;

    /**
     * Reservations of one reader, newest first.
     *
     * @param readerId reader primary key
     * @return reservations with document and card details
     */
    List<ReservationSummary> byReader(String readerId);

    /**
     * One page of all reservations, optionally filtered by status.
     *
     * @param status status filter, may be {@code null}
     * @param page   1-based page number
     * @param size   requested page size
     * @return page ordered by reservation date descending
     */
    Page<ReservationSummary> page(ReservationStatus status, int page, int size);

    /**
     * Reservation row locked by a cancellation.
     *
     * @param reservationId reservation primary key
     * @param readerId      owning reader
     * @param documentId    reserved document
     * @param status        current status
     */
    record ReservationSnapshot(String reservationId, String readerId, String documentId,
                               ReservationStatus status) {
    }

    /**
     * Work unit running inside one transaction.
     *
     * @param <T> result type
     */
    @FunctionalInterface
    interface Work<T> {

        /**
         * Runs the statements.
         *
         * @param connection transaction connection
         * @return result
         * @throws SQLException when a statement fails
         */
        T run(Connection connection) throws SQLException;
    }
}
