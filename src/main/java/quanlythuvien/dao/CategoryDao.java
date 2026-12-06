package quanlythuvien.dao;

import quanlythuvien.model.CategoryRef;

import java.util.List;

/**
 * Read access to the category table for the librarian form dropdown.
 */
@FunctionalInterface
public interface CategoryDao {

    /**
     * Lists all categories.
     *
     * @return categories ordered by name
     */
    List<CategoryRef> findAll();
}
