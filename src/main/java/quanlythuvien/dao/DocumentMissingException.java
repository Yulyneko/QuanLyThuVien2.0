package quanlythuvien.dao;

/**
 * Raised when an update targets a document that vanished between the read and
 * the write.
 */
public class DocumentMissingException extends DataAccessException {

    private static final long serialVersionUID = 1L;

    private final String documentId;

    /**
     * Creates the failure.
     *
     * @param documentId document primary key
     */
    public DocumentMissingException(String documentId) {
        super("Tài liệu không còn tồn tại: " + documentId, null);
        this.documentId = documentId;
    }

    /** @return document primary key */
    public String getDocumentId() {
        return documentId;
    }
}
