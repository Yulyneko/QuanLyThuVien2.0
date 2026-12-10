package quanlythuvien.dao;

import quanlythuvien.model.OptionRef;

import java.util.List;

/**
 * Read access to the supplier list used by the purchase draft form.
 */
@FunctionalInterface
public interface SupplierDao {

    /**
     * Lists suppliers for the dropdown.
     *
     * @return suppliers ordered by name then id
     */
    List<OptionRef> options();
}
