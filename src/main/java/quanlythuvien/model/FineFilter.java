package quanlythuvien.model;

/**
 * Filters applied to the librarian fine list.
 *
 * @param paid     {@code TRUE} for collected fines, {@code FALSE} for open
 *                 ones, {@code null} for both
 * @param type     fine category, {@code null} for all
 * @param readerId reader primary key, {@code null} for all readers
 */
public record FineFilter(Boolean paid, FineType type, String readerId) {

    /**
     * Filter matching every fine.
     *
     * @return empty filter
     */
    public static FineFilter all() {
        return new FineFilter(null, null, null);
    }

    /** @return collected flag, or {@code null} */
    public Boolean getPaid() {
        return paid;
    }

    /** @return fine category, or {@code null} */
    public FineType getType() {
        return type;
    }

    /** @return reader primary key, or {@code null} */
    public String getReaderId() {
        return readerId;
    }
}
