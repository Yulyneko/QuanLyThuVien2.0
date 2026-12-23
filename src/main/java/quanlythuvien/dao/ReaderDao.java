package quanlythuvien.dao;

import quanlythuvien.model.LoanHistory;
import quanlythuvien.model.ReaderForm;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * Write access to {@code reader_detail} plus loan queries for one reader.
 */
public interface ReaderDao {

    /**
     * Counts loans still out: status {@code BORROWED}, {@code OVERDUE} or
     * {@code PENDING_INSPECTION}.
     *
     * @param readerId person primary key
     * @return active loan count
     */
    int activeLoanCount(String readerId);

    /**
     * Counts open loans on a caller-owned connection.
     *
     * @param connection caller-owned connection
     * @param readerId   person primary key
     * @return active loan count
     * @throws SQLException when the query fails
     */
    int activeLoanCount(Connection connection, String readerId) throws SQLException;

    /**
     * Counts unpaid, non-waived fines of a reader.
     *
     * @param readerId person primary key
     * @return unpaid fine count
     */
    long countUnpaidFines(String readerId);

    /**
     * Counts unpaid, non-waived fines on a caller-owned connection.
     *
     * @param connection caller-owned connection
     * @param readerId   person primary key
     * @return unpaid fine count
     * @throws SQLException when the query fails
     */
    long countUnpaidFines(Connection connection, String readerId) throws SQLException;

    /**
     * Reads one page of a reader's loans, newest first.
     *
     * @param readerId person primary key
     * @param page     1-based page number
     * @param size     maximum rows on the page
     * @return loan rows, empty when the reader has none
     */
    List<LoanHistory> history(String readerId, int page, int size);

    /**
     * Counts all loans of a reader.
     *
     * @param readerId person primary key
     * @return total loan count
     */
    long countHistory(String readerId);

    /**
     * Inserts {@code person} and {@code reader_detail} in one transaction.
     *
     * @param form            validated form
     * @param maxBooksAllowed quota to store
     * @return the generated person id
     */
    String create(ReaderForm form, int maxBooksAllowed);

    /**
     * Updates {@code person} contact fields and {@code reader_detail} in one
     * transaction. The username is immutable after creation.
     *
     * @param form            validated form carrying the person id
     * @param maxBooksAllowed quota to store
     * @param actorId         librarian writing, stored as {@code @audit_actor}
     */
    void update(ReaderForm form, int maxBooksAllowed, String actorId);

    /**
     * Toggles {@code reader_detail.active}.
     *
     * @param personId person primary key
     * @param active   new card active flag
     * @param actorId  librarian writing, stored as {@code @audit_actor}
     */
    void setActive(String personId, boolean active, String actorId);
}
