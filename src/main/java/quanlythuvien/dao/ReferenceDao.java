package quanlythuvien.dao;

import quanlythuvien.model.OptionRef;

import java.util.List;

/**
 * Read access to the small reference tables used by the librarian form
 * dropdowns.
 */
public interface ReferenceDao {

    /**
     * Lists publishers.
     *
     * @return publishers ordered by name
     */
    List<OptionRef> publishers();

    /**
     * Lists loan policies.
     *
     * @return loan policies ordered by name
     */
    List<OptionRef> loanPolicies();

    /**
     * Lists authors for the document form.
     *
     * @return authors ordered by full name
     */
    List<OptionRef> authors();
}
