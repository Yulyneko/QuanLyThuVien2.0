package quanlythuvien.dao;

import quanlythuvien.model.DocumentForm;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Locale;

/**
 * Writes the kind-specific detail row of a document and removes stale rows of
 * the other kinds when the document changes type.
 */
final class DocumentDetailWriter {

    private static final String DOC_TYPE_BOOK = "BOOK";
    private static final String DOC_TYPE_MAGAZINE = "MAGAZINE";
    private static final String DOC_TYPE_EBOOK = "EBOOK";
    private static final String DOC_TYPE_RESEARCH_REPORT = "RESEARCH_REPORT";

    private static final String UPSERT_BOOK_DETAIL =
            "INSERT INTO book_detail (document_id, isbn, edition, page_count) VALUES (?, ?, ?, ?) "
                    + "ON DUPLICATE KEY UPDATE isbn = VALUES(isbn), edition = VALUES(edition), "
                    + "page_count = VALUES(page_count)";

    private static final String UPSERT_MAGAZINE_DETAIL =
            "INSERT INTO magazine_detail (document_id, issue_number, frequency) VALUES (?, ?, ?) "
                    + "ON DUPLICATE KEY UPDATE issue_number = VALUES(issue_number), "
                    + "frequency = VALUES(frequency)";

    private static final String UPSERT_EBOOK_DETAIL =
            "INSERT INTO ebook_detail (document_id, file_format, file_size_mb, download_link) "
                    + "VALUES (?, ?, ?, ?) "
                    + "ON DUPLICATE KEY UPDATE file_format = VALUES(file_format), "
                    + "file_size_mb = VALUES(file_size_mb), download_link = VALUES(download_link)";

    private static final String UPSERT_REPORT_DETAIL =
            "INSERT INTO research_report_detail (document_id, institution, `field`) "
                    + "VALUES (?, ?, ?) "
                    + "ON DUPLICATE KEY UPDATE institution = VALUES(institution), "
                    + "`field` = VALUES(`field`)";

    private static final String DELETE_BOOK_DETAIL =
            "DELETE FROM book_detail WHERE document_id = ?";
    private static final String DELETE_MAGAZINE_DETAIL =
            "DELETE FROM magazine_detail WHERE document_id = ?";
    private static final String DELETE_EBOOK_DETAIL =
            "DELETE FROM ebook_detail WHERE document_id = ?";
    private static final String DELETE_REPORT_DETAIL =
            "DELETE FROM research_report_detail WHERE document_id = ?";

    private DocumentDetailWriter() {
    }

    /**
     * Persists the detail row for the form's document type.
     *
     * @param connection  open transaction
     * @param documentId  document primary key
     * @param form        validated form values
     * @param removeStale true during update to clear rows of other types
     * @throws SQLException when a statement fails
     */
    static void save(Connection connection, String documentId, DocumentForm form,
                     boolean removeStale) throws SQLException {
        String type = normalizedType(form);
        if (removeStale) {
            removeOtherTypes(connection, documentId, type);
        }
        switch (type) {
            case DOC_TYPE_BOOK -> upsertBookDetail(connection, documentId, form);
            case DOC_TYPE_MAGAZINE -> upsertMagazineDetail(connection, documentId, form);
            case DOC_TYPE_EBOOK -> upsertEbookDetail(connection, documentId, form);
            case DOC_TYPE_RESEARCH_REPORT -> upsertReportDetail(connection, documentId, form);
            default -> throw new IllegalStateException("Loại tài liệu không hợp lệ: " + type);
        }
    }

    private static void removeOtherTypes(Connection connection, String documentId, String type)
            throws SQLException {
        if (!DOC_TYPE_BOOK.equals(type)) {
            deleteDetail(connection, DELETE_BOOK_DETAIL, documentId);
        }
        if (!DOC_TYPE_MAGAZINE.equals(type)) {
            deleteDetail(connection, DELETE_MAGAZINE_DETAIL, documentId);
        }
        if (!DOC_TYPE_EBOOK.equals(type)) {
            deleteDetail(connection, DELETE_EBOOK_DETAIL, documentId);
        }
        if (!DOC_TYPE_RESEARCH_REPORT.equals(type)) {
            deleteDetail(connection, DELETE_REPORT_DETAIL, documentId);
        }
    }

    private static void deleteDetail(Connection connection, String sql, String documentId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, documentId);
            statement.executeUpdate();
        }
    }

    private static void upsertBookDetail(Connection connection, String documentId, DocumentForm form)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UPSERT_BOOK_DETAIL)) {
            statement.setString(1, documentId);
            statement.setString(2, form.getIsbn());
            statement.setString(3, form.getEdition());
            setNullableInt(statement, 4, form.pageCountValue());
            statement.executeUpdate();
        }
    }

    private static void upsertMagazineDetail(Connection connection, String documentId,
                                             DocumentForm form) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UPSERT_MAGAZINE_DETAIL)) {
            statement.setString(1, documentId);
            statement.setString(2, form.getIssueNumber());
            statement.setString(3, form.getFrequency());
            statement.executeUpdate();
        }
    }

    private static void upsertEbookDetail(Connection connection, String documentId,
                                          DocumentForm form) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UPSERT_EBOOK_DETAIL)) {
            statement.setString(1, documentId);
            statement.setString(2, form.getFileFormat());
            setNullableDecimal(statement, 3, form.fileSizeMbValue());
            statement.setString(4, form.getDownloadLink());
            statement.executeUpdate();
        }
    }

    private static void upsertReportDetail(Connection connection, String documentId,
                                           DocumentForm form) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UPSERT_REPORT_DETAIL)) {
            statement.setString(1, documentId);
            statement.setString(2, form.getInstitution());
            statement.setString(3, form.getResearchField());
            statement.executeUpdate();
        }
    }

    private static void setNullableDecimal(PreparedStatement statement, int index,
                                           BigDecimal value) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.DECIMAL);
        } else {
            statement.setBigDecimal(index, value);
        }
    }

    private static void setNullableInt(PreparedStatement statement, int index, Integer value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.INTEGER);
        } else {
            statement.setInt(index, value);
        }
    }

    private static String normalizedType(DocumentForm form) {
        return form.getDocType() == null
                ? "" : form.getDocType().trim().toUpperCase(Locale.ROOT);
    }
}
