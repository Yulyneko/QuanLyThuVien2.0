package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.DocumentForm;
import quanlythuvien.service.doctype.DocumentTypes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Validation rules for kind-specific document detail fields.
 */
@DisplayName("DocumentDetailsValidator - ebook download link")
class DocumentDetailsValidatorTest {

    @Test
    @DisplayName("http and https download links are accepted and trimmed")
    void normalize_WithHttpLinks_KeepsLink() {
        DocumentForm https = ebookForm(" https://example.test/a.pdf ");
        DocumentDetailsValidator.normalize(https, DocumentTypes.of("EBOOK"));
        assertThat(https.getDownloadLink()).isEqualTo("https://example.test/a.pdf");

        DocumentForm http = ebookForm("HTTP://localhost:8080/doc.pdf");
        DocumentDetailsValidator.normalize(http, DocumentTypes.of("EBOOK"));
        assertThat(http.getDownloadLink()).isEqualTo("HTTP://localhost:8080/doc.pdf");
    }

    @Test
    @DisplayName("blank download links stay null")
    void normalize_WithBlankLink_ClearsLink() {
        DocumentForm form = ebookForm("   ");
        DocumentDetailsValidator.normalize(form, DocumentTypes.of("EBOOK"));
        assertThat(form.getDownloadLink()).isNull();
    }

    @Test
    @DisplayName("non-http schemes, relative paths and malformed URLs are rejected")
    void normalize_WithInvalidLink_ThrowsLibraryException() {
        String[] invalidLinks = {
                "javascript:alert(1)",
                "data:text/html,<h1>hi</h1>",
                "ftp://example.test/a.pdf",
                "http:foo",
                "/files/a.pdf",
                "files/a.pdf",
                "//example.test/a.pdf",
                "http://exa mple.test/a.pdf"
        };
        for (String link : invalidLinks) {
            assertThatThrownBy(() -> DocumentDetailsValidator.normalize(
                    ebookForm(link), DocumentTypes.of("EBOOK")))
                    .isInstanceOf(LibraryException.class)
                    .hasMessage("Liên kết tải phải là URL http hoặc https hợp lệ");
        }
    }

    @Test
    @DisplayName("non-ebook kinds drop the download link without validating it")
    void normalize_WithNonEbook_DropsLink() {
        DocumentForm form = ebookForm("javascript:alert(1)");
        DocumentDetailsValidator.normalize(form, DocumentTypes.of("BOOK"));
        assertThat(form.getDownloadLink()).isNull();
    }

    private static DocumentForm ebookForm(String link) {
        DocumentForm form = new DocumentForm();
        form.setDocType("EBOOK");
        form.setFileFormat("PDF");
        form.setFileSizeMb("12.5");
        form.setDownloadLink(link);
        return form;
    }
}
