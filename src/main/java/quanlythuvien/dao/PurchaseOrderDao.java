package quanlythuvien.dao;

import quanlythuvien.model.Page;
import quanlythuvien.model.PurchaseItem;
import quanlythuvien.model.PurchaseOrder;
import quanlythuvien.model.PurchaseState;
import quanlythuvien.model.Role;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Purchase order and budget persistence.
 * <p>
 * Writes run on a connection supplied by {@link #inTransaction(Work)} so the
 * order row, its items, the status change, the copies created on receiving and
 * the budget debit commit together. Every status UPDATE is prepared by
 * {@link #setAuditActor(Connection, String)} so the schema trigger
 * {@code trg_audit_purchase_order} records the real actor (R40).
 * </p>
 */
public interface PurchaseOrderDao {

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
     * Inserts the order header in {@code DRAFT}.
     *
     * @param connection transaction connection
     * @param draft      header values
     * @return the generated order id
     * @throws SQLException when the insert fails
     */
    String insertOrder(Connection connection, DraftOrder draft) throws SQLException;

    /**
     * Inserts one order line.
     *
     * @param connection    transaction connection
     * @param orderId       order primary key
     * @param item          line values
     * @param documentTitle title read from {@code document_item}
     * @throws SQLException when the insert fails
     */
    void insertItem(Connection connection, String orderId, Item item, String documentTitle)
            throws SQLException;

    /**
     * Reads the title of an existing document, so a draft can never point at a
     * missing {@code document_id} (R42).
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @return title, or empty when the document does not exist
     * @throws SQLException when the query fails
     */
    Optional<String> documentTitle(Connection connection, String documentId) throws SQLException;

    /**
     * Reads the document kind of a document, so a purchase line cannot target
     * a kind that has no physical copies (BR-06).
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @return doc_type, empty when the document does not exist
     * @throws SQLException when the query fails
     */
    Optional<String> documentType(Connection connection, String documentId) throws SQLException;

    /**
     * Locks one order row before a status change.
     *
     * @param connection transaction connection
     * @param orderId    order primary key
     * @return the locked row, or empty when the order does not exist
     * @throws SQLException when the query fails
     */
    Optional<OrderRow> lockOrder(Connection connection, String orderId) throws SQLException;

    /**
     * Reads every line of an order.
     *
     * @param connection transaction connection
     * @param orderId    order primary key
     * @return order lines ordered by id
     * @throws SQLException when the query fails
     */
    List<PurchaseItem> items(Connection connection, String orderId) throws SQLException;

    /**
     * Sets {@code @audit_actor} on the transaction connection so the trigger
     * records the real actor (R40).
     *
     * @param connection transaction connection
     * @param actorId    person performing the transition
     * @throws SQLException when the statement fails
     */
    void setAuditActor(Connection connection, String actorId) throws SQLException;

    /**
     * Reads the stored role of the person performing an action, so approval
     * does not trust the web layer alone.
     *
     * @param connection transaction connection
     * @param personId   person primary key
     * @return stored role, empty when the person does not exist
     * @throws SQLException when the query fails
     */
    Optional<Role> actorRole(Connection connection, String personId) throws SQLException;

    /**
     * Moves the order to {@code SUBMITTED}.
     *
     * @param connection transaction connection
     * @param orderId    order primary key
     * @throws SQLException when the update fails
     */
    void markSubmitted(Connection connection, String orderId) throws SQLException;

    /**
     * Moves the order to {@code APPROVED} and records the approver.
     *
     * @param connection transaction connection
     * @param orderId    order primary key
     * @param actorId    admin approving the order
     * @param approvedAt approval timestamp from the service clock
     * @throws SQLException when the update fails
     */
    void markApproved(Connection connection, String orderId, String actorId,
                      LocalDateTime approvedAt) throws SQLException;

    /**
     * Moves the order to {@code RECEIVED} and records the receiving time.
     *
     * @param connection transaction connection
     * @param orderId    order primary key
     * @param receivedAt receiving timestamp from the service clock
     * @throws SQLException when the update fails
     */
    void markReceived(Connection connection, String orderId, LocalDateTime receivedAt)
            throws SQLException;

    /**
     * Moves the order to {@code CANCELLED} with its mandatory reason.
     *
     * @param connection transaction connection
     * @param orderId    order primary key
     * @param reason     cancellation reason
     * @throws SQLException when the update fails
     */
    void markCancelled(Connection connection, String orderId, String reason) throws SQLException;

    /**
     * Locks the budget of one fiscal year (R41).
     *
     * @param connection transaction connection
     * @param fiscalYear year taken from {@code order_date}
     * @return the locked budget, or empty when the year has no budget row
     * @throws SQLException when the query fails
     */
    Optional<BudgetRow> lockBudget(Connection connection, int fiscalYear) throws SQLException;

    /**
     * Adds a received order total to the budget already spent (R41).
     *
     * @param connection transaction connection
     * @param budgetId   budget primary key
     * @param amount     order total
     * @throws SQLException when the update fails
     */
    void addSpent(Connection connection, String budgetId, BigDecimal amount) throws SQLException;

    /**
     * Sums the totals of the approved orders of one fiscal year that are not
     * received yet (R41).
     * <p>
     * Approval reserves money: without this sum two approved orders could each
     * fit the remaining budget on their own and only the second receiving would
     * fail. Receiving moves the amount from committed to spent, cancelling an
     * approved order releases it.
     * </p>
     *
     * @param connection     transaction connection
     * @param fiscalYear     year taken from {@code order_date}
     * @param excludeOrderId order being approved, never counted against itself
     * @return committed amount, zero when no order qualifies
     * @throws SQLException when the query fails
     */
    BigDecimal committedCost(Connection connection, int fiscalYear, String excludeOrderId)
            throws SQLException;

    /**
     * Reads the loan policy of a document, so a received copy is shelved in a
     * zone of the same policy (BR-06).
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @return policy id, empty when the document does not exist
     * @throws SQLException when the query fails
     */
    Optional<String> loanPolicyOfDocument(Connection connection, String documentId)
            throws SQLException;

    /**
     * Locks the first slot with free capacity in a zone of the given loan
     * policy, ordered by slot id, so the allocation is deterministic (R42).
     *
     * @param connection   transaction connection
     * @param loanPolicyId policy the slot zone must serve
     * @return slot primary key, or empty when every matching slot is full
     * @throws SQLException when the query fails
     */
    Optional<String> lockSlotWithRoom(Connection connection, String loanPolicyId)
            throws SQLException;

    /**
     * Tells whether a supplier row exists, so a draft with an unknown supplier
     * is rejected with a business message instead of a foreign key failure.
     *
     * @param connection transaction connection
     * @param supplierId supplier primary key
     * @return true when the supplier exists
     * @throws SQLException when the query fails
     */
    boolean supplierExists(Connection connection, String supplierId) throws SQLException;

    /**
     * One page of orders, optionally filtered by state.
     *
     * @param status state filter, {@code null} for every state
     * @param page   1-based page number
     * @param size   requested page size
     * @return page of orders ordered by order date descending
     */
    Page<PurchaseOrder> page(PurchaseState status, int page, int size);

    /**
     * Reads one order with its lines.
     *
     * @param orderId order primary key
     * @return the order, or empty when it does not exist
     */
    Optional<PurchaseOrder> find(String orderId);

    /**
     * Header values of a new draft.
     *
     * @param supplierId supplier primary key
     * @param orderDate  date from the service clock
     * @param totalCost  sum of the line totals
     * @param createdBy  acting librarian, may be {@code null}
     */
    record DraftOrder(String supplierId, LocalDate orderDate, BigDecimal totalCost,
                      String createdBy) {
    }

    /**
     * Line values of a new draft.
     *
     * @param documentId document primary key
     * @param quantity   number of copies ordered
     * @param unitPrice  price of one copy
     */
    record Item(String documentId, int quantity, BigDecimal unitPrice) {
    }

    /**
     * Order header locked for a status change.
     *
     * @param id         order primary key
     * @param supplierId supplier primary key
     * @param orderDate  order date, source of the budget fiscal year
     * @param status     current state
     * @param totalCost  sum of the line totals
     */
    record OrderRow(String id, String supplierId, LocalDate orderDate, PurchaseState status,
                    BigDecimal totalCost) {
    }

    /**
     * Budget row locked for approval or receiving.
     *
     * @param id          budget primary key
     * @param totalAmount allocated amount
     * @param spentAmount amount already spent
     */
    record BudgetRow(String id, BigDecimal totalAmount, BigDecimal spentAmount) {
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
