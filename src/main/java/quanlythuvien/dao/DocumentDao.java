package quanlythuvien.dao;

import quanlythuvien.model.CategoryRef;
import quanlythuvien.model.CopyLocation;
import quanlythuvien.model.Document;

import java.util.List;
import java.util.Optional;

/**
 * Read-only catalog access used by the public search pages.
 * <p>
 * Page numbers are 1-based at every layer. {@code keyword} and
 * {@code categoryId} are optional; {@code null} or blank means "no filter".
 * </p>
 */
public interface DocumentDao {

    /**
     * Returns one page of matching documents ordered by title.
     *
     * @param keyword    title fragment, may be {@code null}
     * @param categoryId category filter, may be {@code null}
     * @param page       1-based page number
     * @param size       maximum rows on the page
     * @return matching documents, empty when none
     */
    default List<Document> search(String keyword, String categoryId, int page, int size) {
        return search(new DocumentSearch(keyword, categoryId, null, false, null), page, size);
    }

    /**
     * Counts documents matching the same filters as {@link #search}.
     *
     * @param keyword    title fragment, may be {@code null}
     * @param categoryId category filter, may be {@code null}
     * @return total number of matching documents
     */
    default long count(String keyword, String categoryId) {
        return count(new DocumentSearch(keyword, categoryId, null, false, null));
    }

    /**
     * Returns one page of matching documents with the catalog facets applied.
     *
     * @param filter search facets, must not be {@code null}
     * @param page   1-based page number
     * @param size   maximum rows on the page
     * @return matching documents, empty when none
     */
    List<Document> search(DocumentSearch filter, int page, int size);

    /**
     * Counts documents matching the same filters as the filtered search.
     *
     * @param filter search facets, must not be {@code null}
     * @return total number of matching documents
     */
    long count(DocumentSearch filter);

    /**
     * Loads a single document with its availability and ebook link.
     *
     * @param documentId document primary key
     * @return the document, or empty when it does not exist
     */
    Optional<Document> find(String documentId);

    /**
     * Copies of a document with their shelf address, ordered by barcode.
     *
     * @param documentId document primary key
     * @return copy locations, empty when the id is blank or unknown
     */
    List<CopyLocation> locations(String documentId);

    /**
     * Counts physical copies in status {@code AVAILABLE}.
     *
     * @param documentId document primary key
     * @return available copy count
     */
    int availableCopies(String documentId);

    /**
     * Counts catalog titles.
     *
     * @return number of {@code document_item} rows
     */
    long countDocuments();

    /**
     * Counts physical copies.
     *
     * @return number of {@code document_copy} rows
     */
    long countCopies();

    /**
     * Counts categories.
     *
     * @return number of {@code category} rows
     */
    long countCategories();

    /**
     * Lists categories for the filter dropdown, ordered by name.
     *
     * @return category options, empty when the catalog has none
     */
    List<CategoryRef> categories();
}
