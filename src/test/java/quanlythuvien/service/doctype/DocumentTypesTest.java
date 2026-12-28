package quanlythuvien.service.doctype;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.Document;
import quanlythuvien.error.LibraryException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the document-kind hierarchy and its factory.
 */
@DisplayName("DocumentTypes - factory and polymorphic behaviour")
class DocumentTypesTest {

    private static final Document BOOK_ROW = new Document("DOC-1", "Java", "CNTT", "NXB GD",
            2020, "005.133", "978-604-0-11111-1", 2, 4, null, "BOOK", "Robert C. Martin",
            "Mô tả ngắn");

    @Test
    @DisplayName("of maps every stored code, case-insensitively")
    void of_MapsKnownCodes() {
        assertThat(DocumentTypes.of("BOOK").getCode()).isEqualTo("BOOK");
        assertThat(DocumentTypes.of(" magazine ").getCode()).isEqualTo("MAGAZINE");
        assertThat(DocumentTypes.of("Ebook").getCode()).isEqualTo("EBOOK");
        assertThat(DocumentTypes.of("RESEARCH_REPORT").getCode()).isEqualTo("RESEARCH_REPORT");
    }

    @Test
    @DisplayName("of rejects blanks and unknown codes with a user-facing message")
    void of_RejectsUnknownCodes() {
        assertThatThrownBy(() -> DocumentTypes.of("COMIC"))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Loại tài liệu không hợp lệ");
        assertThatThrownBy(() -> DocumentTypes.of("   "))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Loại tài liệu không hợp lệ");
        assertThatThrownBy(() -> DocumentTypes.of(null))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Loại tài liệu không hợp lệ");
    }

    @Test
    @DisplayName("only the ebook refuses physical copies and reservations")
    void allowsPhysicalCopies_IsFalseOnlyForEbooks() {
        assertThat(DocumentTypes.of("BOOK").allowsPhysicalCopies()).isTrue();
        assertThat(DocumentTypes.of("MAGAZINE").allowsPhysicalCopies()).isTrue();
        assertThat(DocumentTypes.of("RESEARCH_REPORT").allowsPhysicalCopies()).isTrue();
        assertThat(DocumentTypes.of("EBOOK").allowsPhysicalCopies()).isFalse();
        assertThat(DocumentTypes.of("EBOOK").isReservable()).isFalse();
        assertThat(DocumentTypes.of("BOOK").isReservable()).isTrue();
    }

    @Test
    @DisplayName("only the book stores ISBN and page count")
    void storesBookDetails_IsTrueOnlyForBooks() {
        assertThat(DocumentTypes.of("BOOK").storesBookDetails()).isTrue();
        assertThat(DocumentTypes.of("MAGAZINE").storesBookDetails()).isFalse();
        assertThat(DocumentTypes.of("EBOOK").storesBookDetails()).isFalse();
        assertThat(DocumentTypes.of("RESEARCH_REPORT").storesBookDetails()).isFalse();
    }

    @Test
    @DisplayName("describe combines the kind label with the row being shown")
    void describe_UsesLabelAndRow() {
        String description = DocumentTypes.of("BOOK").describe(BOOK_ROW);

        assertThat(description)
                .startsWith("Sách in — ")
                .contains("005.133")
                .contains("2020");
    }

    @Test
    @DisplayName("describe tolerates a null row")
    void describe_WithNullRow_DoesNotThrow() {
        assertThat(DocumentTypes.of("EBOOK").describe(null))
                .isEqualTo("Tài liệu điện tử — đọc trực tuyến qua liên kết tải,"
                        + " không có bản sao để mượn hoặc đặt trước.");
    }

    @Test
    @DisplayName("labelOf maps stored codes and keeps unknown or blank values safe")
    void labelOf_MapsKnownCodesAndFallsBack() {
        assertThat(DocumentTypes.labelOf(" BOOK ")).isEqualTo("Sách in");
        assertThat(DocumentTypes.labelOf("EBOOK")).isEqualTo("Tài liệu điện tử");
        assertThat(DocumentTypes.labelOf(" comic ")).isEqualTo("comic");
        assertThat(DocumentTypes.labelOf("   ")).isEmpty();
        assertThat(DocumentTypes.labelOf(null)).isEmpty();
    }

    @Test
    @DisplayName("all returns the four kinds in form order")
    void all_ReturnsFourKinds() {
        List<DocumentType> types = DocumentTypes.all();

        assertThat(types).hasSize(4);
        assertThat(types).extracting(DocumentType::getCode)
                .containsExactly("BOOK", "MAGAZINE", "EBOOK", "RESEARCH_REPORT");
        assertThat(types).extracting(DocumentType::getLabel)
                .doesNotContainNull();
    }
}
