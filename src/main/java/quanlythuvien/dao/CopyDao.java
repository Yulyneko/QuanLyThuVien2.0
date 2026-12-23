package quanlythuvien.dao;

import quanlythuvien.model.OptionRef;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.OptionalInt;

/**
 * Access to physical copies and their slot capacity.
 */
public interface CopyDao {

    /**
     * Inserts one copy. Task 12 reuses this exact signature for the checkout
     * flow.
     *
     * @param documentId document the copy belongs to
     * @param barcode    unique barcode printed on the copy
     * @param slotId     physical slot holding the copy
     * @return the generated copy id
     */
    String addCopy(String documentId, String barcode, String slotId);

    /**
     * Inserts one copy on a transaction connection already held by the caller,
     * so receiving a purchase order can create every copy, update the order and
     * debit the budget in one atomic unit.
     *
     * @param connection transaction connection
     * @param documentId document the copy belongs to
     * @param barcode    unique barcode printed on the copy
     * @param slotId     physical slot holding the copy
     * @return the generated copy id
     * @throws java.sql.SQLException when the insert fails
     */
    String addCopy(Connection connection, String documentId, String barcode, String slotId)
            throws SQLException;

    /**
     * Counts copies that still occupy space in a slot. Discarded copies do not
     * count, matching the capacity trigger.
     *
     * @param slotId slot primary key
     * @return number of non-discarded copies in the slot
     */
    int countActiveInSlot(String slotId);

    /**
     * Tells whether a document already owns at least one physical copy.
     *
     * @param documentId document primary key
     * @return {@code true} when at least one copy exists
     */
    boolean hasCopies(String documentId);

    /**
     * Reads a slot capacity.
     *
     * @param slotId slot primary key
     * @return capacity, or empty when the slot does not exist
     */
    OptionalInt capacityOf(String slotId);

    /**
     * Lists slots for the copy form dropdown.
     *
     * @return slots ordered by id
     */
    List<OptionRef> slots();
}
