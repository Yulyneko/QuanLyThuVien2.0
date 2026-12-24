package quanlythuvien.dao;

import quanlythuvien.model.CopyStatus;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.LoanSummary;
import quanlythuvien.model.Page;
import quanlythuvien.model.Role;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Loan writes and reads.
 * <p>
 * Writes run inside {@link #inTransaction(Work)} so the copy row lock, the
 * reservation update, the copy state change and the loan insert commit or roll
 * back together. The database triggers stay the final authority: a rejected
 * transition surfaces as a {@link java.sql.SQLException} with SQLSTATE
 * {@code 45000} and the service translates it into a user-facing message.
 * </p>
 */
public interface LoanDao {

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
     * Locks a copy row for the duration of the checkout transaction.
     *
     * @param connection transaction connection
     * @param copyId     copy primary key
     * @return the locked copy, or empty when it does not exist
     * @throws SQLException when the query fails
     */
    Optional<CopySnapshot> lockCopy(Connection connection, String copyId) throws SQLException;

    /**
     * Locks the reader row so concurrent checkouts for the same reader run one
     * at a time; the quota count is read after this lock.
     *
     * @param connection transaction connection
     * @param readerId   reader primary key
     * @return the reader id, or empty when no {@code reader_detail} row exists
     * @throws SQLException when the query fails
     */
    Optional<String> lockReader(Connection connection, String readerId) throws SQLException;

    /**
     * Locks the oldest live hold for a reader on a document. Holds whose
     * deadline is at or before {@code now} do not authorise a checkout.
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @param readerId   reader primary key
     * @param now        caller clock bound to the expiry comparison
     * @return reservation id, or empty when the reader has no live hold
     * @throws SQLException when the query fails
     */
    Optional<String> findPendingReservation(Connection connection, String documentId,
                                            String readerId, LocalDateTime now) throws SQLException;

    /**
     * Moves a reserved copy back to {@code AVAILABLE} before the loan insert.
     *
     * @param connection transaction connection
     * @param copyId     copy primary key
     * @throws SQLException when the trigger rejects the transition
     */
    void promoteToAvailable(Connection connection, String copyId) throws SQLException;

    /**
     * Marks a pending reservation as fulfilled.
     *
     * @param connection    transaction connection
     * @param reservationId reservation primary key
     * @throws SQLException when the update fails
     */
    void fulfillReservation(Connection connection, String reservationId) throws SQLException;

    /**
     * Inserts a {@code BORROWED} loan; the trigger moves the copy to
     * {@code ON_LOAN}.
     *
     * @param connection transaction connection
     * @param readerId   reader primary key
     * @param copyId     copy primary key
     * @param borrowDate checkout date
     * @param dueDate    due date
     * @return the generated loan id
     * @throws SQLException when a trigger rejects the insert
     */
    String insert(Connection connection, String readerId, String copyId, LocalDate borrowDate,
                  LocalDate dueDate) throws SQLException;

    /**
     * Locks a loan row for a state transition.
     *
     * @param connection transaction connection
     * @param loanId     loan primary key
     * @return the locked loan, or empty when it does not exist
     * @throws SQLException when the query fails
     */
    Optional<LoanSnapshot> lockLoan(Connection connection, String loanId) throws SQLException;

    /**
     * Sets the loan status to {@code PENDING_INSPECTION}; the triggers move
     * the copy. The trigger keeps {@code requestedAt} when it is supplied, so
     * the caller's clock stays authoritative.
     *
     * @param connection  transaction connection
     * @param loanId      loan primary key
     * @param requestedAt return request timestamp from the service clock
     * @throws SQLException when a trigger rejects the update
     */
    void markPendingInspection(Connection connection, String loanId, LocalDateTime requestedAt)
            throws SQLException;

    /**
     * Closes a loan and records the copy outcome in one transaction.
     *
     * @param connection transaction connection
     * @param inspection inspection outcome
     * @throws SQLException when a trigger rejects the update
     */
    void completeInspection(Connection connection, Inspection inspection) throws SQLException;

    /**
     * Locks a loan row for a renewal and reads the fields the rules need.
     *
     * @param connection transaction connection
     * @param loanId     loan primary key
     * @return the locked loan, or empty when it does not exist
     * @throws SQLException when the query fails
     */
    Optional<RenewalSnapshot> lockForRenew(Connection connection, String loanId) throws SQLException;

    /**
     * Reads the document owning a copy, used for the reservation check.
     *
     * @param connection transaction connection
     * @param copyId     copy primary key
     * @return document id, or empty when the copy does not exist
     * @throws SQLException when the query fails
     */
    Optional<String> documentOfCopy(Connection connection, String copyId) throws SQLException;

    /**
     * Locks the document row so concurrent availability checks on one title
     * serialize (returns and walk-in loans against the same queue).
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @return the locked row's {@code doc_type}, or empty when it does not exist
     * @throws SQLException when the query fails
     */
    Optional<String> lockDocument(Connection connection, String documentId) throws SQLException;

    /**
     * Counts copies of the document that are currently {@code AVAILABLE}.
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @return available copy count
     * @throws SQLException when the query fails
     */
    long countAvailableCopies(Connection connection, String documentId) throws SQLException;

    /**
     * Counts open fines of a reader (BR-12: no renewal while a fine is unpaid).
     *
     * @param connection transaction connection
     * @param readerId   reader primary key
     * @return number of fines with {@code paid = FALSE AND waived_by IS NULL}
     * @throws SQLException when the query fails
     */
    long countUnpaidFines(Connection connection, String readerId) throws SQLException;

    /**
     * Counts holds waiting for a document (BR-12: no renewal while reserved).
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @return number of reservations in {@code PENDING}
     * @throws SQLException when the query fails
     */
    long countPendingReservations(Connection connection, String documentId) throws SQLException;

    /**
     * Counts copies of a document currently held as {@code RESERVED}.
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @return number of copies in {@code RESERVED}
     * @throws SQLException when the query fails
     */
    long countReservedCopies(Connection connection, String documentId) throws SQLException;

    /**
     * Moves excess {@code RESERVED} copies of a document back to
     * {@code AVAILABLE} so the number held never exceeds the pending queue.
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @return number of copies released
     * @throws SQLException when the update fails
     */
    int releaseReservedCopies(Connection connection, String documentId) throws SQLException;

    /**
     * Extends the due date and increments {@code renew_count}.
     *
     * @param connection transaction connection
     * @param loanId     loan primary key
     * @param dueDate    new due date
     * @throws SQLException when the update fails
     */
    void extend(Connection connection, String loanId, LocalDate dueDate) throws SQLException;

    /**
     * Reads the role stored for a person, so renewal authority never trusts
     * the session shape alone.
     *
     * @param connection transaction connection
     * @param personId   person primary key
     * @return stored role, or empty when the person is missing
     * @throws SQLException when the query fails
     */
    Optional<Role> actorRole(Connection connection, String personId) throws SQLException;

    /**
     * Reads one loan with reader and copy details.
     *
     * @param loanId loan primary key
     * @return the loan, or empty when it does not exist
     */
    Optional<LoanSummary> find(String loanId);

    /**
     * One page of loans, optionally filtered by status.
     *
     * @param status status filter, may be {@code null}
     * @param page   1-based page number
     * @param size   requested page size
     * @return page of loans ordered by borrow date descending
     */
    Page<LoanSummary> page(LoanStatus status, int page, int size);

    /**
     * Loans the reader still has out, including pending inspections.
     *
     * @param readerId reader primary key
     * @return active loans ordered by due date
     */
    List<LoanSummary> activeByReader(String readerId);

    /**
     * Moves every loan past its due date from {@code BORROWED} to
     * {@code OVERDUE}.
     * <p>
     * The background sweep calls this on a timer. It is deliberately not part
     * of the read methods: an HTTP GET must not write rows, and a reader page
     * that changed loan state would also break the "GET is safe" guarantee the
     * CSRF filter relies on.
     * </p>
     *
     * @return number of loans moved
     * @throws DataAccessException when the update fails
     */
    int markOverdue();

    /**
     * Copy row locked by checkout.
     *
     * @param copyId      copy primary key
     * @param documentId  owning document
     * @param status      current copy status
     * @param loanDays    loan term of the document policy, in days
     * @param maxRenewals renewal limit of the document policy
     */
    record CopySnapshot(String copyId, String documentId, CopyStatus status,
                        int loanDays, int maxRenewals) {
    }

    /**
     * Loan row locked by a transition.
     *
     * @param loanId           loan primary key
     * @param copyId           copy primary key
     * @param status           current status
     * @param returnRequestedAt timestamp the reader asked for a return
     * @param readerId         borrowing reader
     */
    record LoanSnapshot(String loanId, String copyId, LoanStatus status,
                        LocalDateTime returnRequestedAt, String readerId) {

        /**
         * Snapshot without the return request timestamp or reader.
         *
         * @param loanId loan primary key
         * @param copyId copy primary key
         * @param status current loan status
         */
        public LoanSnapshot(String loanId, String copyId, LoanStatus status) {
            this(loanId, copyId, status, null, null);
        }

        /**
         * Snapshot without the reader id.
         *
         * @param loanId           loan primary key
         * @param copyId           copy primary key
         * @param status           current loan status
         * @param returnRequestedAt timestamp the reader asked for a return
         */
        public LoanSnapshot(String loanId, String copyId, LoanStatus status,
                            LocalDateTime returnRequestedAt) {
            this(loanId, copyId, status, returnRequestedAt, null);
        }
    }

    /**
     * Inspection outcome written by {@link #completeInspection}.
     *
     * @param loanId      loan primary key
     * @param copyId      copy primary key
     * @param copyStatus  status the copy moves to (available, damaged or lost)
     * @param inspectorId librarian who inspected
     * @param returnDate  return date
     * @param inspectedAt inspection timestamp
     */
    record Inspection(String loanId, String copyId, CopyStatus copyStatus, String inspectorId,
                      LocalDate returnDate, LocalDateTime inspectedAt) {
    }

    /**
     * Loan row locked for a renewal.
     *
     * @param loanId      loan primary key
     * @param readerId    borrowing reader
     * @param copyId      physical copy
     * @param dueDate     current due date
     * @param status      current status
     * @param renewCount  renewals already used
     * @param loanDays    loan term of the document policy, in days
     * @param maxRenewals renewal limit of the document policy
     */
    record RenewalSnapshot(String loanId, String readerId, String copyId, LocalDate dueDate,
                           LoanStatus status, int renewCount, int loanDays, int maxRenewals) {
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
