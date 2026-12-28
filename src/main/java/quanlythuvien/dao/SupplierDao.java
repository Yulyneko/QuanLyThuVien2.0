package quanlythuvien.dao;

import quanlythuvien.model.OptionRef;
import quanlythuvien.model.Supplier;

import java.util.List;
import java.util.Optional;

/**
 * Read and write access to {@code supplier}.
 */
public interface SupplierDao {

    /**
     * Lists suppliers for the dropdown.
     *
     * @return suppliers ordered by name then id
     */
    List<OptionRef> options();

    /**
     * Lists every supplier for the management screen.
     *
     * @return suppliers ordered by name then id
     */
    List<Supplier> findAll();

    /**
     * Reads one supplier.
     *
     * @param id supplier primary key
     * @return the supplier, empty when the id is unknown
     */
    Optional<Supplier> findById(String id);

    /**
     * Inserts a supplier with a generated primary key.
     *
     * @param supplier supplier values without an id
     * @return the generated supplier id
     */
    String insert(Supplier supplier);

    /**
     * Updates the editable fields of a supplier.
     *
     * @param supplier supplier values including the id
     */
    void update(Supplier supplier);

    /**
     * Deletes a supplier that has no purchase order.
     *
     * @param id supplier primary key
     */
    void delete(String id);

    /**
     * Counts purchase orders that reference a supplier.
     *
     * @param supplierId supplier primary key
     * @return number of linked purchase orders
     */
    int countOrders(String supplierId);
}
