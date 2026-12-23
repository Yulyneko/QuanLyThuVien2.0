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
 * @param isbn               ISBN from {@code book_detail}, {@code null} for non-books
 * @param availableCopies    copies in status {@code AVAILABLE}
 * @param totalCopies        all physical copies of the document
 * @param ebookLink          download link when an {@code ebook_detail} row exists, may be {@code null}
 * @param docType            {@code document_item.doc_type}, e.g. {@code BOOK} or {@code EBOOK}
 * @param authors            author names joined with {@code ", "}, may be {@code null}
 * @param description        short catalog description, may be {@code null}
 */
public record Document(
        String id,
        String title,
        String categoryName,
        String publisherName,
        Integer publishYear,
        String classificationCode,
        String isbn,
        int availableCopies,
        int totalCopies,
        String ebookLink,
        String docType,
        String authors,
        String description) {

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

    /** @return ISBN, {@code null} when the document is not a printed book */
    public String getIsbn() {
        return isbn;
    }

    /** @return author names joined with {@code ", "}, {@code null} when unset */
    public String getAuthors() {
        return authors;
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

    /** @return {@code document_item.doc_type} */
    public String getDocType() {
        return docType;
    }

    /** @return short catalog description, {@code null} when unset */
    public String getDescription() {
        return description;
    }
}
