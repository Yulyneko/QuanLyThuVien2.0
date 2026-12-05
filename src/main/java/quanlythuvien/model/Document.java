package quanlythuvien.model;

/**
 * Immutable catalog row shown by the search and detail pages.
 *
 * @param id                 document primary key ({@code document_item.id})
 * @param title              document title, shown escaped by the JSP
 * @param categoryName       human-readable category name, may be {@code null}
 * @param publisherName      publisher name, may be {@code null}
 * @param publishYear        publish year, may be {@code null}
 * @param classificationCode Dewey/LoC code from {@code category}, may be {@code null}
 * @param availableCopies    copies in status {@code AVAILABLE}
 * @param totalCopies        all physical copies of the document
 * @param ebookLink          download link when an {@code ebook_detail} row exists, may be {@code null}
 */
public record Document(
        String id,
        String title,
        String categoryName,
        String publisherName,
        Integer publishYear,
        String classificationCode,
        int availableCopies,
        int totalCopies,
        String ebookLink) {

    // Bean-style getters: JSP EL 3.0 (Tomcat 8.5/9) resolves properties through
    // getX(), which record accessors do not provide.

    /** @return document primary key */
    public String getId() {
        return id;
    }

    /** @return document title */
    public String getTitle() {
        return title;
    }

    /** @return category name */
    public String getCategoryName() {
        return categoryName;
    }

    /** @return publisher name */
    public String getPublisherName() {
        return publisherName;
    }

    /** @return publish year */
    public Integer getPublishYear() {
        return publishYear;
    }

    /** @return Dewey/LoC classification code */
    public String getClassificationCode() {
        return classificationCode;
    }

    /** @return available copy count */
    public int getAvailableCopies() {
        return availableCopies;
    }

    /** @return total copy count */
    public int getTotalCopies() {
        return totalCopies;
    }

    /** @return ebook download link */
    public String getEbookLink() {
        return ebookLink;
    }
}
