package quanlythuvien.service.doctype;

import quanlythuvien.error.LibraryException;

import java.util.List;
import java.util.Locale;

/**
 * Factory that turns the {@code doc_type} stored in the database into the
 * matching {@link DocumentType}.
 * <p>
 * A single place maps the four codes, so an unknown code fails with the same
 * message everywhere instead of falling through a chain of {@code if}
 * statements in the callers.
 * </p>
 */
public final class DocumentTypes {

    private static final String CODE_BOOK = "BOOK";
    private static final String CODE_MAGAZINE = "MAGAZINE";
    private static final String CODE_EBOOK = "EBOOK";
    private static final String CODE_RESEARCH_REPORT = "RESEARCH_REPORT";

    private DocumentTypes() {
    }

    /**
     * Builds the document kind for a stored code.
     *
     * @param code value of {@code document_item.doc_type}, case-insensitive
     * @return the matching kind, never {@code null}
     * @throws LibraryException when the code is blank or unknown
     */
    public static DocumentType of(String code) {
        String normalized = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        switch (normalized) {
            case CODE_BOOK:
                return new BookType();
            case CODE_MAGAZINE:
                return new MagazineType();
            case CODE_EBOOK:
                return new EbookType();
            case CODE_RESEARCH_REPORT:
                return new ResearchReportType();
            default:
                throw new LibraryException("Loại tài liệu không hợp lệ");
        }
    }

    /**
     * All kinds, in the order shown by the catalog form.
     *
     * @return immutable list of the four kinds
     */
    public static List<DocumentType> all() {
        return List.of(new BookType(), new MagazineType(), new EbookType(), new ResearchReportType());
    }

    /**
     * Vietnamese name for a stored code, for labels in reports and lists.
     *
     * @param code value of {@code document_item.doc_type}, may be {@code null}
     * @return display label; the trimmed code when unknown, or an empty string
     *         when blank
     */
    public static String labelOf(String code) {
        if (code == null || code.isBlank()) {
            return "";
        }
        try {
            return of(code).getLabel();
        } catch (LibraryException e) {
            return code.trim();
        }
    }
}
