package quanlythuvien.service.doctype;

import quanlythuvien.model.Document;

/**
 * Behaviour shared by the four kinds of catalog item.
 * <p>
 * The database keeps the kind in {@code document_item.doc_type} and the
 * kind-specific columns in four one-to-one tables. This hierarchy decides what
 * the kind may do, so the rest of the code asks the object instead of comparing
 * raw strings.
 * </p>
 * <p>
 * It sits next to {@code service.policy} rather than in {@code model} because
 * its subclasses raise {@link quanlythuvien.service.LibraryException} when a
 * form carries an unknown code.
 * </p>
 */
public abstract class DocumentType {

    private final String code;
    private final String label;

    /**
     * Creates a document kind.
     *
     * @param code  stable code stored in {@code document_item.doc_type}
     * @param label Vietnamese name shown in the user interface
     */
    protected DocumentType(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /**
     * Stable code stored in the database.
     *
     * @return the code, never {@code null}
     */
    public final String getCode() {
        return code;
    }

    /**
     * Vietnamese name shown in the user interface.
     *
     * @return the label, never {@code null}
     */
    public final String getLabel() {
        return label;
    }

    /**
     * Tells whether the kind exists as physical copies.
     *
     * @return {@code true} when copies may be created
     */
    public abstract boolean allowsPhysicalCopies();

    /**
     * Tells whether an ISBN and a page count are meaningful.
     *
     * @return {@code true} for printed books
     */
    public abstract boolean storesBookDetails();

    /**
     * A reservation needs a physical copy to hand over, so the answer follows
     * {@link #allowsPhysicalCopies()}.
     *
     * @return {@code true} when a reader may reserve this kind
     */
    public boolean isReservable() {
        return allowsPhysicalCopies();
    }

    /**
     * One-sentence description for the detail page. The shared part uses the
     * row being displayed; each subclass supplies the sentence that differs.
     *
     * @param document row being displayed, may be {@code null}
     * @return short Vietnamese description
     */
    public final String describe(Document document) {
        StringBuilder text = new StringBuilder(label).append(" — ").append(usageNote());
        if (document != null && document.getPublishYear() != null) {
            text.append(" Xuất bản năm ").append(document.getPublishYear()).append('.');
        }
        if (document != null && document.getClassificationCode() != null
                && !document.getClassificationCode().isBlank()) {
            text.append(" Phân loại ").append(document.getClassificationCode()).append('.');
        }
        return text.toString();
    }

    /**
     * Sentence that only this kind can answer.
     *
     * @return short Vietnamese sentence
     */
    protected abstract String usageNote();

    @Override
    public final String toString() {
        return code;
    }
}
