package quanlythuvien.dao;

import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.FineFilter;
import quanlythuvien.model.FineSummary;
import quanlythuvien.model.FineType;
import quanlythuvien.model.Page;
import quanlythuvien.model.Role;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Fine reads and writes plus the audit trail used by the waiver.
 * <p>
 * Writes run inside {@link #inTransaction(Work)} so the fine row, its payment
 * state and the audit row commit together. Amounts are calculated in Java; the
 * schema trigger only recalculates overdue rows whose amount is zero.
 * </p>
 */
public interface FineDao {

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
     * Reads the loan facts needed to assess a fine.
     *
     * @param connection transaction connection
     * @param loanId     loan primary key
     * @return due date and document price, or empty when the loan is missing
     * @throws SQLException when the query fails
     */
    Optional<LoanFine> loanForFine(Connection connection, String loanId) throws SQLException;

    /**
     * Locks the loan row so concurrent assessments serialize and only one fine
     * per category is inserted (R38).
     *
     * @param connection transaction connection
     * @param loanId     loan primary key
     * @throws SQLException when the query fails
     */
    void lockLoan(Connection connection, String loanId) throws SQLException;

    /**
     * Suppresses the schema audit trigger for the waiver UPDATE so
     * {@code AuditService} stays the only writer of the audit row (R37).
     *
     * @param connection transaction connection
     * @throws SQLException when the session flag cannot be set
     */
    void suppressTriggers(Connection connection) throws SQLException;

    /**
     * Restores the session trigger flag so the next borrower of this pooled
     * connection still gets every schema trigger (audit and guards).
     *
     * @param connection transaction connection
     */
    void restoreTriggers(Connection connection);

    /**
     * Tells whether the loan already carries a fine of this category.
     *
     * @param connection transaction connection
     * @param loanId     loan primary key
     * @param fineType   fine category
     * @return true when a row exists
     * @throws SQLException when the query fails
     */
    boolean exists(Connection connection, String loanId, FineType fineType) throws SQLException;

    /**
     * Inserts one fine row with an id from {@link GeneratedIds}.
     *
     * @param connection transaction connection
     * @param fine       fine values
     * @return the generated fine id
     * @throws SQLException when the insert fails
     */
    String insert(Connection connection, FineInsert fine) throws SQLException;

    /**
     * Locks a fine row before a payment or waiver.
     *
     * @param connection transaction connection
     * @param fineId     fine primary key
     * @return the locked fine, or empty when it does not exist
     * @throws SQLException when the query fails
     */
    Optional<FineRow> lockFine(Connection connection, String fineId) throws SQLException;

    /**
     * Marks a fine as collected.
     *
     * @param connection  transaction connection
     * @param fineId      fine primary key
     * @param paymentDate collection date from the service clock
     * @param collectorId librarian who collected the money
     * @throws SQLException when the update fails
     */
    void markPaid(Connection connection, String fineId, LocalDate paymentDate, String collectorId)
            throws SQLException;

    /**
     * Marks a fine as waived with its mandatory reason.
     *
     * @param connection transaction connection
     * @param fineId     fine primary key
     * @param reason     waiver reason
     * @param adminId    admin who waived it
     * @param waivedAt   waiver timestamp from the service clock
     * @throws SQLException when the update fails
     */
    void markWaived(Connection connection, String fineId, String reason, String adminId,
                    LocalDateTime waivedAt) throws SQLException;

    /**
     * Reads the role stored for a person, so the waiver never trusts the route.
     *
     * @param connection transaction connection
     * @param personId   person primary key
     * @return stored role, or empty when the person is missing
     * @throws SQLException when the query fails
     */
    Optional<Role> actorRole(Connection connection, String personId) throws SQLException;

    /**
     * One page of fines, optionally filtered.
     *
     * @param filter filters to apply, never {@code null}
     * @param page   1-based page number
     * @param size   requested page size
     * @return page of fines ordered by creation time descending
     */
    Page<FineSummary> page(FineFilter filter, int page, int size);

    /**
     * All fines of one reader, newest first.
     *
     * @param readerId reader primary key
     * @return reader fines
     */
    List<FineSummary> byReader(String readerId);

    /**
     * All fines of one loan, newest first.
     *
     * @param loanId loan primary key
     * @return loan fines
     */
    List<FineSummary> byLoan(String loanId);

    /**
     * Reads one fine.
     *
     * @param fineId fine primary key
     * @return the fine, or empty when it does not exist
     */
    Optional<FineSummary> find(String fineId);

    /**
     * Loan facts needed by the assessment.
     *
     * @param loanId  loan primary key
     * @param dueDate due date
     * @param price   document price at assessment time
     */
    record LoanFine(String loanId, LocalDate dueDate, BigDecimal price) {
    }

    /**
     * Fine row to insert.
     *
     * @param loanId      loan primary key
     * @param fineType    fine category
     * @param damageLevel damage severity, only for {@code DAMAGE}
     * @param basePrice   document price at assessment time
     * @param daysLate    number of late days, zero for damage fines
     * @param amount      fine amount in whole dong
     */
    record FineInsert(String loanId, FineType fineType, DamageLevel damageLevel,
                      BigDecimal basePrice, int daysLate, BigDecimal amount) {
    }

    /**
     * Fine row locked before a payment or waiver.
     *
     * @param fineId   fine primary key
     * @param loanId   loan primary key
     * @param paid     true once collected
     * @param waivedBy admin who waived the fine, may be {@code null}
     */
    record FineRow(String fineId, String loanId, boolean paid, String waivedBy) {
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
