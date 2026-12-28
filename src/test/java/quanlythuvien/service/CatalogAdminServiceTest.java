package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.CategoryDao;
import quanlythuvien.dao.CopyDao;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.DocumentMissingException;
import quanlythuvien.dao.DocumentWriteDao;
import quanlythuvien.dao.ReferenceDao;
import quanlythuvien.dao.SlotFullException;
import quanlythuvien.dao.SlotMissingException;
import quanlythuvien.model.CategoryRef;
import quanlythuvien.model.DocumentForm;
import quanlythuvien.model.OptionRef;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Write-side catalog rules: field validation, duplicate barcode translation and
 * slot capacity. DAOs are mocked so the tests describe the service contract
 * without a database.
 */
@DisplayName("CatalogAdminService - document and copy write rules")
class CatalogAdminServiceTest {

    private static final String DOCUMENT_ID = "DOC-1";
    private static final String SLOT_ID = "SL1";
    private static final String BARCODE = "BC-009";

    private DocumentWriteDao documentWriteDao;
    private CategoryDao categoryDao;
    private CopyDao copyDao;
    private ReferenceDao referenceDao;
    private CatalogAdminService service;

    @BeforeEach
    void setUp() {
        documentWriteDao = mock(DocumentWriteDao.class);
        categoryDao = mock(CategoryDao.class);
        copyDao = mock(CopyDao.class);
        referenceDao = mock(ReferenceDao.class);
        service = new CatalogAdminService(documentWriteDao, categoryDao, copyDao, referenceDao);
    }

    @Test
    @DisplayName("price 0 is rejected before the DAO is touched")
    void createDocument_WithZeroPrice_ThrowsLibraryException() {
        DocumentForm form = validBook();
        form.setPrice("0");

        assertThatThrownBy(() -> service.createDocument(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Giá phải lớn hơn 0");
        verifyNoInteractions(documentWriteDao);
    }

    @Test
    @DisplayName("negative price is rejected")
    void createDocument_WithNegativePrice_ThrowsLibraryException() {
        DocumentForm form = validBook();
        form.setPrice("-15000");

        assertThatThrownBy(() -> service.createDocument(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Giá phải lớn hơn 0");
    }

    @Test
    @DisplayName("blank title is rejected")
    void createDocument_WithBlankTitle_ThrowsLibraryException() {
        DocumentForm form = validBook();
        form.setTitle("   ");

        assertThatThrownBy(() -> service.createDocument(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Tên tài liệu không được để trống");
    }

    @Test
    @DisplayName("unknown document type is rejected")
    void createDocument_WithUnknownType_ThrowsLibraryException() {
        DocumentForm form = validBook();
        form.setDocType("COMIC");

        assertThatThrownBy(() -> service.createDocument(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Loại tài liệu không hợp lệ");
    }

    @Test
    @DisplayName("publish year before 1500 is rejected")
    void createDocument_WithAncientPublishYear_ThrowsLibraryException() {
        DocumentForm form = validBook();
        form.setPublishYear("1200");

        assertThatThrownBy(() -> service.createDocument(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Năm xuất bản phải nằm trong khoảng 1500 đến "
                        + CatalogAdminService.maxPublishYear());
    }

    @Test
    @DisplayName("publish year beyond the current year + 1 is rejected")
    void createDocument_WithFuturePublishYear_ThrowsLibraryException() {
        DocumentForm form = validBook();
        form.setPublishYear(String.valueOf(CatalogAdminService.maxPublishYear() + 1));

        assertThatThrownBy(() -> service.createDocument(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Năm xuất bản phải nằm trong khoảng 1500 đến "
                        + CatalogAdminService.maxPublishYear());
    }

    @Test
    @DisplayName("missing loan policy is rejected")
    void createDocument_WithoutLoanPolicy_ThrowsLibraryException() {
        DocumentForm form = validBook();
        form.setLoanPolicyId("");

        assertThatThrownBy(() -> service.createDocument(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Chính sách mượn không được để trống");
    }

    @Test
    @DisplayName("a valid book is created and its new id returned")
    void createDocument_WithValidBook_ReturnsGeneratedId() {
        DocumentForm form = validBook();
        when(documentWriteDao.create(form)).thenReturn(DOCUMENT_ID);

        assertThat(service.createDocument(form)).isEqualTo(DOCUMENT_ID);
        verify(documentWriteDao).create(form);
    }

    @Test
    @DisplayName("duplicate ISBN is translated to a Vietnamese message")
    void createDocument_WithDuplicateIsbn_TranslatesConstraintViolation() {
        DocumentForm form = validBook();
        when(documentWriteDao.create(form)).thenThrow(new DataAccessException("insert failed",
                new SQLIntegrityConstraintViolationException(
                        "Duplicate entry '978-1' for key 'book_detail.isbn'")));

        assertThatThrownBy(() -> service.createDocument(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("ISBN đã tồn tại");
    }

    @Test
    @DisplayName("unknown category foreign key is translated")
    void createDocument_WithUnknownCategory_TranslatesConstraintViolation() {
        DocumentForm form = validBook();
        when(documentWriteDao.create(form)).thenThrow(new DataAccessException("insert failed",
                new SQLIntegrityConstraintViolationException(
                        "Cannot add or update a child row: a foreign key constraint fails "
                                + "(`thuvien`.`document_item`, CONSTRAINT `fk_document_category` ...)")));

        assertThatThrownBy(() -> service.createDocument(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Thể loại không tồn tại");
    }

    @Test
    @DisplayName("non-constraint database failures are not disguised")
    void createDocument_WithGenericDatabaseFailure_RethrowsDataAccessException() {
        DocumentForm form = validBook();
        DataAccessException failure = new DataAccessException("connection lost", new SQLException("boom"));
        when(documentWriteDao.create(form)).thenThrow(failure);

        assertThatThrownBy(() -> service.createDocument(form)).isSameAs(failure);
    }

    @Test
    @DisplayName("updating an unknown document is rejected")
    void updateDocument_WithUnknownId_ThrowsLibraryException() {
        when(documentWriteDao.findForm("DOC-404")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateDocument("DOC-404", validBook()))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Không tìm thấy tài liệu DOC-404");
    }

    @Test
    @DisplayName("updating a document that vanished between read and write is a user error")
    void updateDocument_WhenRecordVanished_ThrowsLibraryException() {
        DocumentForm form = validBook();
        when(documentWriteDao.findForm(DOCUMENT_ID)).thenReturn(Optional.of(form));
        doThrow(new DocumentMissingException(DOCUMENT_ID))
                .when(documentWriteDao).update(DOCUMENT_ID, form);

        assertThatThrownBy(() -> service.updateDocument(DOCUMENT_ID, form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Tài liệu không còn tồn tại");
    }

    @Test
    @DisplayName("price with more than two decimals is rejected")
    void createDocument_WithThreeDecimalPrice_ThrowsLibraryException() {
        DocumentForm form = validBook();
        form.setPrice("150000.123");

        assertThatThrownBy(() -> service.createDocument(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Giá tối đa 2 chữ số thập phân");
        verifyNoInteractions(documentWriteDao);
    }

    @Test
    @DisplayName("price above the DECIMAL(12,2) range is rejected")
    void createDocument_WithPriceAboveRange_ThrowsLibraryException() {
        DocumentForm form = validBook();
        form.setPrice("10000000000");

        assertThatThrownBy(() -> service.createDocument(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Giá không được vượt quá 9999999999.99");
        verifyNoInteractions(documentWriteDao);
    }

    @Test
    @DisplayName("updating a known document delegates to the DAO")
    void updateDocument_WithKnownId_Delegates() {
        DocumentForm form = validBook();
        when(documentWriteDao.findForm(DOCUMENT_ID)).thenReturn(Optional.of(form));

        service.updateDocument(DOCUMENT_ID, form);

        verify(documentWriteDao).update(DOCUMENT_ID, form);
    }

    @Test
    @DisplayName("changing the kind of a document that already has copies is rejected")
    void updateDocument_ChangingTypeWithCopies_Rejected() {
        DocumentForm form = validBook();
        form.setDocType("EBOOK");
        when(documentWriteDao.findForm(DOCUMENT_ID)).thenReturn(Optional.of(validBook()));
        when(copyDao.hasCopies(DOCUMENT_ID)).thenReturn(true);

        assertThatThrownBy(() -> service.updateDocument(DOCUMENT_ID, form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Không thể đổi loại tài liệu khi đã có bản sao");
        verify(documentWriteDao, never()).update(any(), any());
    }

    @Test
    @DisplayName("changing the kind of a document without copies is allowed")
    void updateDocument_ChangingTypeWithoutCopies_Delegates() {
        DocumentForm form = validBook();
        form.setDocType("MAGAZINE");
        when(documentWriteDao.findForm(DOCUMENT_ID)).thenReturn(Optional.of(validBook()));
        when(copyDao.hasCopies(DOCUMENT_ID)).thenReturn(false);

        service.updateDocument(DOCUMENT_ID, form);

        verify(documentWriteDao).update(DOCUMENT_ID, form);
    }

    @Test
    @DisplayName("keeping the kind of a document with copies is allowed")
    void updateDocument_SameTypeWithCopies_Delegates() {
        DocumentForm form = validBook();
        DocumentForm current = validBook();
        when(documentWriteDao.findForm(DOCUMENT_ID)).thenReturn(Optional.of(current));
        when(copyDao.hasCopies(DOCUMENT_ID)).thenReturn(true);

        service.updateDocument(DOCUMENT_ID, form);

        verify(documentWriteDao).update(DOCUMENT_ID, form);
    }

    @Test
    @DisplayName("a copy is added when the slot still has room")
    void addCopy_WithFreeSlot_ReturnsGeneratedId() {
        when(documentWriteDao.findForm(DOCUMENT_ID)).thenReturn(Optional.of(validBook()));
        when(copyDao.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID)).thenReturn("CPY-1");

        assertThat(service.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID)).isEqualTo("CPY-1");
    }

    @Test
    @DisplayName("duplicate barcode is translated to a Vietnamese message")
    void addCopy_WithDuplicateBarcode_ThrowsLibraryException() {
        when(documentWriteDao.findForm(DOCUMENT_ID)).thenReturn(Optional.of(validBook()));
        when(copyDao.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID)).thenThrow(new DataAccessException(
                "insert failed",
                new SQLIntegrityConstraintViolationException(
                        "Duplicate entry 'BC-009' for key 'uq_copy_barcode'")));

        assertThatThrownBy(() -> service.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Mã vạch đã tồn tại");
    }

    @Test
    @DisplayName("a slot holding its capacity is rejected by the transactional DAO")
    void addCopy_WithFullSlot_ThrowsLibraryException() {
        when(documentWriteDao.findForm(DOCUMENT_ID)).thenReturn(Optional.of(validBook()));
        when(copyDao.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID))
                .thenThrow(new SlotFullException(SLOT_ID, 2));

        assertThatThrownBy(() -> service.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Ô kệ đã đầy (sức chứa 2 bản sao)");
    }

    @Test
    @DisplayName("the database trigger message is translated when a race fills the slot")
    void addCopy_WithTriggerCapacityError_ThrowsLibraryException() {
        when(documentWriteDao.findForm(DOCUMENT_ID)).thenReturn(Optional.of(validBook()));
        SQLException trigger = new SQLException("O ke da day", "45000");
        when(copyDao.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID))
                .thenThrow(new DataAccessException("insert failed", trigger));

        assertThatThrownBy(() -> service.addCopy(DOCUMENT_ID, BARCODE, SLOT_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Ô kệ đã đầy");
    }

    @Test
    @DisplayName("unknown slot is rejected")
    void addCopy_WithUnknownSlot_ThrowsLibraryException() {
        when(documentWriteDao.findForm(DOCUMENT_ID)).thenReturn(Optional.of(validBook()));
        when(copyDao.addCopy(DOCUMENT_ID, BARCODE, "SL404"))
                .thenThrow(new SlotMissingException("SL404"));

        assertThatThrownBy(() -> service.addCopy(DOCUMENT_ID, BARCODE, "SL404"))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Không tìm thấy ô kệ SL404");
    }

    @Test
    @DisplayName("unknown document is rejected before the slot check")
    void addCopy_WithUnknownDocument_ThrowsLibraryException() {
        when(documentWriteDao.findForm("DOC-404")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.addCopy("DOC-404", BARCODE, SLOT_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Không tìm thấy tài liệu DOC-404");
        verifyNoInteractions(copyDao);
    }

    @Test
    @DisplayName("blank barcode is rejected")
    void addCopy_WithBlankBarcode_ThrowsLibraryException() {
        when(documentWriteDao.findForm(DOCUMENT_ID)).thenReturn(Optional.of(validBook()));

        assertThatThrownBy(() -> service.addCopy(DOCUMENT_ID, "  ", SLOT_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Mã vạch không được để trống");
    }

    @Test
    @DisplayName("lookup lists are delegated to their DAOs")
    void lookupLists_AreDelegated() {
        when(categoryDao.findAll()).thenReturn(List.of(new CategoryRef("CNTT", "Công nghệ")));
        when(referenceDao.publishers()).thenReturn(List.of(new OptionRef("P1", "NXB Giáo dục")));
        when(referenceDao.loanPolicies()).thenReturn(List.of(new OptionRef("LP1", "Sinh viên")));
        when(copyDao.slots()).thenReturn(List.of(new OptionRef(SLOT_ID, "Kệ A")));

        assertThat(service.categories()).extracting(CategoryRef::id).containsExactly("CNTT");
        assertThat(service.publishers()).extracting(OptionRef::id).containsExactly("P1");
        assertThat(service.loanPolicies()).extracting(OptionRef::id).containsExactly("LP1");
        assertThat(service.slots()).extracting(OptionRef::id).containsExactly(SLOT_ID);
    }

    @Test
    @DisplayName("findDocument loads the linked author names into the edit form")
    void findDocument_WithKnownId_LoadsAuthorNames() {
        DocumentForm form = validBook();
        when(documentWriteDao.findForm(DOCUMENT_ID)).thenReturn(Optional.of(form));
        when(documentWriteDao.authorNamesOf(DOCUMENT_ID)).thenReturn(List.of("Nguyễn Văn A", "Trần B"));

        assertThat(service.findDocument(" " + DOCUMENT_ID + " ")).contains(form);
        assertThat(form.getAuthors()).isEqualTo("Nguyễn Văn A, Trần B");
    }

    @Test
    @DisplayName("author names are trimmed, de-duplicated and blanks dropped")
    void createDocument_NormalizesAuthors() {
        DocumentForm form = validBook();
        form.setAuthors(" Nguyễn Văn A,  nguyễn văn a , , Trần  B ");
        when(documentWriteDao.create(any(DocumentForm.class))).thenReturn(DOCUMENT_ID);

        service.createDocument(form);

        assertThat(form.getAuthors()).isEqualTo("Nguyễn Văn A, Trần B");
    }

    @Test
    @DisplayName("more than twenty authors are rejected")
    void createDocument_WithTooManyAuthors_ThrowsLibraryException() {
        DocumentForm form = validBook();
        form.setAuthors(java.util.stream.IntStream.rangeClosed(1, 21)
                .mapToObj(i -> "Tác giả " + i)
                .collect(java.util.stream.Collectors.joining(", ")));

        assertThatThrownBy(() -> service.createDocument(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Tối đa 20 tác giả");
    }

    @Test
    @DisplayName("an author name longer than 150 characters is rejected")
    void createDocument_WithTooLongAuthorName_ThrowsLibraryException() {
        DocumentForm form = validBook();
        form.setAuthors("A".repeat(151));

        assertThatThrownBy(() -> service.createDocument(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Tên tác giả tối đa 150 ký tự");
    }

    @Test
    @DisplayName("blank author separators normalize to no author")
    void createDocument_WithBlankAuthors_ClearsAuthors() {
        DocumentForm form = validBook();
        form.setAuthors("  ,  ");
        when(documentWriteDao.create(any(DocumentForm.class))).thenReturn(DOCUMENT_ID);

        service.createDocument(form);

        assertThat(form.getAuthors()).isNull();
    }

    @Test
    @DisplayName("findDocument normalizes blank ids to empty")
    void findDocument_WithBlankId_ReturnsEmpty() {
        assertThat(service.findDocument("  ")).isEmpty();
        verify(documentWriteDao, org.mockito.Mockito.never()).findForm(anyString());
    }

    @Test
    @DisplayName("create without a book keeps book detail fields out of the payload")
    void createDocument_WithMagazine_ClearsBookFields() {
        DocumentForm form = validBook();
        form.setDocType("MAGAZINE");
        form.setIssueNumber(" 12 ");
        form.setFrequency("Hàng tháng");
        when(documentWriteDao.create(any(DocumentForm.class))).thenReturn(DOCUMENT_ID);

        service.createDocument(form);

        assertThat(form.getIsbn()).isNull();
        assertThat(form.getPageCount()).isNull();
        assertThat(form.getEdition()).isNull();
        assertThat(form.getIssueNumber()).isEqualTo("12");
        assertThat(form.getFrequency()).isEqualTo("Hàng tháng");
        assertThat(form.getDownloadLink()).isNull();
    }

    @Test
    @DisplayName("ebook and research report keep their own detail fields")
    void createDocument_WithEbookAndReport_NormalizesOwnDetails() {
        DocumentForm ebook = validBook();
        ebook.setDocType("EBOOK");
        ebook.setFileFormat(" PDF ");
        ebook.setFileSizeMb("12.50");
        ebook.setDownloadLink("https://example.test/a.pdf");
        when(documentWriteDao.create(any(DocumentForm.class))).thenReturn(DOCUMENT_ID);
        service.createDocument(ebook);
        assertThat(ebook.getIsbn()).isNull();
        assertThat(ebook.getFileFormat()).isEqualTo("PDF");
        assertThat(ebook.getFileSizeMb()).isEqualTo("12.50");
        assertThat(ebook.getIssueNumber()).isNull();

        DocumentForm report = validBook();
        report.setDocType("RESEARCH_REPORT");
        report.setInstitution(" Đại học Bách khoa ");
        report.setResearchField("Khoa học máy tính");
        service.createDocument(report);
        assertThat(report.getInstitution()).isEqualTo("Đại học Bách khoa");
        assertThat(report.getResearchField()).isEqualTo("Khoa học máy tính");
        assertThat(report.getFileFormat()).isNull();
    }

    @Test
    @DisplayName("ebook file size must be positive and fit the decimal column")
    void createDocument_WithInvalidEbookSize_ThrowsLibraryException() {
        DocumentForm form = validBook();
        form.setDocType("EBOOK");
        form.setFileSizeMb("0");
        assertThatThrownBy(() -> service.createDocument(form))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("Dung lượng");

        form.setFileSizeMb("12.555");
        assertThatThrownBy(() -> service.createDocument(form))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("chữ số thập phân");
    }

    private static DocumentForm validBook() {
        DocumentForm form = new DocumentForm();
        form.setTitle("Lập trình Java");
        form.setDocType("BOOK");
        form.setCategoryId("CNTT");
        form.setPublisherId("P1");
        form.setPublishYear("2020");
        form.setPrice("150000");
        form.setLoanPolicyId("LP1");
        form.setDescription("Giáo trình");
        form.setIsbn("978-604-0-00001-1");
        form.setPageCount("320");
        return form;
    }
}
