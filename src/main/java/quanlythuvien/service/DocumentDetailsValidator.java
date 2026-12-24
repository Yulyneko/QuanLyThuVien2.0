package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import quanlythuvien.model.DocumentForm;
import quanlythuvien.service.doctype.DocumentType;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;

/**
 * Validates and normalizes the fields that belong to one document kind,
 * clearing the detail fields of the other kinds so the stored payload matches
 * the selected type.
 */
final class DocumentDetailsValidator {

    private static final int MAX_ISBN_LENGTH = 20;
    private static final int MAX_EDITION_LENGTH = 50;
    private static final int MAX_ISSUE_LENGTH = 30;
    private static final int MAX_FREQUENCY_LENGTH = 30;
    private static final int MAX_FILE_FORMAT_LENGTH = 20;
    private static final int MAX_DOWNLOAD_LINK_LENGTH = 255;
    private static final int MAX_INSTITUTION_LENGTH = 150;
    private static final int MAX_RESEARCH_FIELD_LENGTH = 100;
    private static final int MAX_DECIMAL_SCALE = 2;
    private static final BigDecimal MAX_FILE_SIZE_MB = new BigDecimal("9999.99");

    private static final String TYPE_MAGAZINE = "MAGAZINE";
    private static final String TYPE_EBOOK = "EBOOK";
    private static final String TYPE_REPORT = "RESEARCH_REPORT";

    private DocumentDetailsValidator() {
    }

    /**
     * Normalizes the detail fields in place for the given document type.
     *
     * @param form raw form whose detail fields are updated
     * @param type validated document kind
     */
    static void normalize(DocumentForm form, DocumentType type) {
        normalizeBookDetails(form, type);
        normalizeMagazineDetails(form, type);
        normalizeEbookDetails(form, type);
        normalizeReportDetails(form, type);
    }

    private static void normalizeBookDetails(DocumentForm form, DocumentType type) {
        boolean isBook = type.storesBookDetails();
        form.setIsbn(isBook ? normalizeIsbn(form.getIsbn()) : null);
        form.setPageCount(isBook ? normalizePageCount(form.getPageCount()) : null);
        form.setEdition(isBook ? limited(form.getEdition(), MAX_EDITION_LENGTH, "Lần xuất bản") : null);
    }

    private static void normalizeMagazineDetails(DocumentForm form, DocumentType type) {
        boolean isMagazine = TYPE_MAGAZINE.equals(type.getCode());
        form.setIssueNumber(isMagazine
                ? limited(form.getIssueNumber(), MAX_ISSUE_LENGTH, "Số kỳ") : null);
        form.setFrequency(isMagazine
                ? limited(form.getFrequency(), MAX_FREQUENCY_LENGTH, "Tần suất") : null);
    }

    private static void normalizeEbookDetails(DocumentForm form, DocumentType type) {
        boolean isEbook = TYPE_EBOOK.equals(type.getCode());
        form.setFileFormat(isEbook
                ? limited(form.getFileFormat(), MAX_FILE_FORMAT_LENGTH, "Định dạng tệp") : null);
        form.setFileSizeMb(isEbook ? normalizeFileSizeMb(form.getFileSizeMb()) : null);
        form.setDownloadLink(isEbook
                ? normalizeDownloadLink(form.getDownloadLink()) : null);
    }

    private static String normalizeDownloadLink(String rawLink) {
        String link = limited(rawLink, MAX_DOWNLOAD_LINK_LENGTH, "Liên kết tải");
        if (link == null) {
            return null;
        }
        URI uri;
        try {
            uri = new URI(link);
        } catch (URISyntaxException e) {
            throw new LibraryException("Liên kết tải phải là URL http hoặc https hợp lệ", e);
        }
        String scheme = uri.getScheme();
        boolean httpScheme = "http".equalsIgnoreCase(scheme)
                || "https".equalsIgnoreCase(scheme);
        if (!uri.isAbsolute() || !httpScheme || uri.getHost() == null
                || uri.getHost().isBlank()) {
            throw new LibraryException("Liên kết tải phải là URL http hoặc https hợp lệ");
        }
        return link;
    }

    private static void normalizeReportDetails(DocumentForm form, DocumentType type) {
        boolean isReport = TYPE_REPORT.equals(type.getCode());
        form.setInstitution(isReport
                ? limited(form.getInstitution(), MAX_INSTITUTION_LENGTH, "Cơ quan báo cáo") : null);
        form.setResearchField(isReport
                ? limited(form.getResearchField(), MAX_RESEARCH_FIELD_LENGTH, "Lĩnh vực") : null);
    }

    private static String limited(String rawValue, int maxLength, String label) {
        String value = DocumentFormValidator.optionalText(rawValue);
        if (value != null && value.length() > maxLength) {
            throw new LibraryException(label + " tối đa " + maxLength + " ký tự");
        }
        return value;
    }

    private static String normalizeFileSizeMb(String rawSize) {
        if (rawSize == null || rawSize.isBlank()) {
            return null;
        }
        BigDecimal size;
        try {
            size = new BigDecimal(rawSize.trim());
        } catch (NumberFormatException e) {
            throw new LibraryException("Dung lượng tệp không hợp lệ", e);
        }
        if (size.signum() <= 0) {
            throw new LibraryException("Dung lượng tệp phải lớn hơn 0");
        }
        if (size.scale() > MAX_DECIMAL_SCALE) {
            throw new LibraryException("Dung lượng tệp tối đa " + MAX_DECIMAL_SCALE
                    + " chữ số thập phân");
        }
        if (size.compareTo(MAX_FILE_SIZE_MB) > 0) {
            throw new LibraryException("Dung lượng tệp không được vượt quá "
                    + MAX_FILE_SIZE_MB.toPlainString() + " MB");
        }
        return size.toPlainString();
    }

    private static String normalizeIsbn(String rawIsbn) {
        String isbn = DocumentFormValidator.optionalText(rawIsbn);
        if (isbn != null && isbn.length() > MAX_ISBN_LENGTH) {
            throw new LibraryException("ISBN tối đa " + MAX_ISBN_LENGTH + " ký tự");
        }
        return isbn;
    }

    private static String normalizePageCount(String rawPageCount) {
        if (rawPageCount == null || rawPageCount.isBlank()) {
            return null;
        }
        int pageCount;
        try {
            pageCount = Integer.parseInt(rawPageCount.trim());
        } catch (NumberFormatException e) {
            throw new LibraryException("Số trang không hợp lệ", e);
        }
        if (pageCount <= 0) {
            throw new LibraryException("Số trang phải lớn hơn 0");
        }
        return String.valueOf(pageCount);
    }
}
