package quanlythuvien.model;

/**
 * Catalog counters for the dashboard.
 * <p>
 * Controller ruling R2: this task shows catalog counts only. Loan and fine
 * counters are added in Task 13; none are faked here.
 * </p>
 *
 * @param documentCount number of titles in {@code document_item}
 * @param copyCount     number of physical copies in {@code document_copy}
 * @param categoryCount number of rows in {@code category}
 */
public record CatalogStats(long documentCount, long copyCount, long categoryCount) {

    /** @return number of catalog titles */
    public long getDocumentCount() {
        return documentCount;
    }

    /** @return number of physical copies */
    public long getCopyCount() {
        return copyCount;
    }

    /** @return number of categories */
    public long getCategoryCount() {
        return categoryCount;
    }
}
