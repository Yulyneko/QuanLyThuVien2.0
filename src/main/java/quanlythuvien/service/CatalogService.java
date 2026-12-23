package quanlythuvien.service;

import quanlythuvien.dao.DocumentDao;
import quanlythuvien.model.CatalogStats;
import quanlythuvien.model.CategoryRef;
import quanlythuvien.model.CopyLocation;
import quanlythuvien.model.Document;
import quanlythuvien.model.Page;

import java.util.List;
import java.util.Optional;

/**
 * Read-side catalog use cases for the dashboard and public search pages.
 * <p>
 * Page numbers are 1-based here, in the DAO and in the UI. Blank filters are
 * normalized to {@code null}, so the SQL layer simply skips them. Titles are
 * never rewritten: escaping for HTML is the JSP's job via {@code <c:out>}.
 * </p>
 */
public final class CatalogService {

    /** Page size used by the catalog list (large covers, five rows per page). */
    public static final int DEFAULT_PAGE_SIZE = 5;

    /** Upper bound that keeps {@code (page - 1) * size} inside {@code int}. */
    public static final int MAX_PAGE = 10_000;

    /** Upper bound for a requested page size. */
    public static final int MAX_PAGE_SIZE = 100;

    private final DocumentDao documentDao;

    /**
     * Creates the service.
     *
     * @param documentDao catalog data access
     */
    public CatalogService(DocumentDao documentDao) {
        this.documentDao = documentDao;
    }

    /**
     * Searches one page of documents.
     *
     * @param keyword    title fragment, may be blank
     * @param categoryId category filter, may be blank
     * @param page       1-based page number; values below 1 fall back to 1
     * @param size       page size; values below 1 fall back to 1
     * @return matching documents ordered by title
     */
    public List<Document> search(String keyword, String categoryId, int page, int size) {
        return documentDao.search(normalizeKeyword(keyword), normalizeCategoryId(categoryId),
                normalizePage(page), normalizeSize(size));
    }

    /**
     * Searches one page and adds the total number of matches.
     *
     * @param keyword    title fragment, may be blank
     * @param categoryId category filter, may be blank
     * @param page       1-based page number; values below 1 fall back to 1
     * @param size       page size; values below 1 fall back to 1
     * @return page of documents with its 1-based page number and total
     */
    public Page<Document> page(String keyword, String categoryId, int page, int size) {
        String normalizedKeyword = normalizeKeyword(keyword);
        String normalizedCategory = normalizeCategoryId(categoryId);
        int pageNumber = normalizePage(page);
        int pageSize = normalizeSize(size);
        List<Document> items = documentDao.search(normalizedKeyword, normalizedCategory, pageNumber, pageSize);
        long total = documentDao.count(normalizedKeyword, normalizedCategory);
        return new Page<>(items, pageNumber, pageSize, total);
    }

    /**
     * Loads a document for the detail page.
     *
     * @param documentId document primary key
     * @return the document, or empty when the id is blank or unknown
     */
    public Optional<Document> find(String documentId) {
        if (documentId == null || documentId.isBlank()) {
            return Optional.empty();
        }
        return documentDao.find(documentId.trim());
    }

    /**
     * Counts available physical copies of one document.
     *
     * @param documentId document primary key
     * @return available copy count, 0 for a blank id
     */
    public int availableCopies(String documentId) {
        if (documentId == null || documentId.isBlank()) {
            return 0;
        }
        return documentDao.availableCopies(documentId.trim());
    }

    /**
     * Copies of one document with their shelf address.
     *
     * @param documentId document primary key
     * @return copy locations, empty for a blank id
     */
    public List<CopyLocation> locations(String documentId) {
        if (documentId == null || documentId.isBlank()) {
            return List.of();
        }
        return documentDao.locations(documentId.trim());
    }

    /**
     * Catalog counters for the dashboard (R2: no loan/fine numbers yet).
     *
     * @return document, copy and category counts
     */
    public CatalogStats stats() {
        return new CatalogStats(
                documentDao.countDocuments(),
                documentDao.countCopies(),
                documentDao.countCategories());
    }

    /**
     * Category options for the search filter.
     *
     * @return categories ordered by name
     */
    public List<CategoryRef> categories() {
        return documentDao.categories();
    }

    private static String normalizeKeyword(String keyword) {
        if (keyword == null) {
            return null;
        }
        String trimmed = keyword.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String normalizeCategoryId(String categoryId) {
        if (categoryId == null) {
            return null;
        }
        String trimmed = categoryId.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static int normalizePage(int page) {
        return Math.min(Math.max(page, 1), MAX_PAGE);
    }

    private static int normalizeSize(int size) {
        return Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    }
}
