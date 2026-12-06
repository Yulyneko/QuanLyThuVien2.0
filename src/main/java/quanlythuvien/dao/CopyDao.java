package quanlythuvien.dao;

import quanlythuvien.model.OptionRef;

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
     * Counts copies that still occupy space in a slot. Discarded copies do not
     * count, matching the capacity trigger.
     *
     * @param slotId slot primary key
     * @return number of non-discarded copies in the slot
     */
    int countActiveInSlot(String slotId);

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
