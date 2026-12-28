package quanlythuvien.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.DocumentDao;
import quanlythuvien.dao.DocumentSearch;
import quanlythuvien.model.CopyLocation;
import quanlythuvien.model.Document;
import quanlythuvien.model.Page;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link CatalogService} using a fake DAO.
 * <p>
 * SQL escaping and JDBC access are the DAO's responsibility; the service only
 * normalizes paging input and delegates. Titles are passed through unchanged so
 * the JSP can escape them with {@code <c:out>}.
 * </p>
 */
@DisplayName("CatalogService - search, detail, availability")
class CatalogServiceTest {

    private static final int PAGE_SIZE = 10;
    private static final String SCRIPT_TITLE = "<script>alert(1)</script>";

    private DocumentDao documentDao;
    private CatalogService catalogService;

    @BeforeEach
    void setUp() {
        documentDao = mock(DocumentDao.class);
        catalogService = new CatalogService(documentDao);
    }

    @Test
    @DisplayName("empty keyword and page 0 start at page 1")
    void page_WithEmptyKeywordAndZeroPage_StartsAtPageOne() {
        when(documentDao.search(isNull(), isNull(), anyInt(), anyInt()))
                .thenReturn(List.of());
        when(documentDao.count(isNull(), isNull())).thenReturn(0L);

        Page<Document> page = catalogService.page("", null, 0, PAGE_SIZE);

        assertThat(page.page()).isEqualTo(1);
        verify(documentDao).search(null, null, 1, PAGE_SIZE);
    }

    @Test
    @DisplayName("availableCopies delegates with the exact document id")
    void availableCopies_DelegatesWithDocumentId() {
        when(documentDao.availableCopies("DOC-001")).thenReturn(3);

        int available = catalogService.availableCopies("DOC-001");

        assertThat(available).isEqualTo(3);
        verify(documentDao).availableCopies("DOC-001");
    }

    @Test
    @DisplayName("locations delegates with the trimmed document id")
    void locations_DelegatesWithDocumentId() {
        CopyLocation row = new CopyLocation("CP001", "AVAILABLE", "Z1 > Kệ A > R1 > 01");
        when(documentDao.locations("DOC-001")).thenReturn(List.of(row));

        assertThat(catalogService.locations(" DOC-001 ")).containsExactly(row);
        assertThat(row.getStatusLabel()).isEqualTo("Sẵn sàng");
        assertThat(new CopyLocation("CP002", "WEIRD", null).getStatusLabel()).isEqualTo("WEIRD");
        assertThat(new CopyLocation("CP003", null, null).getStatusLabel()).isEmpty();
    }

    @Test
    @DisplayName("a title containing <script> passes through the service unchanged")
    void search_WithScriptTitle_ReturnsTitleUnchanged() {
        Document document = document("DOC-001", SCRIPT_TITLE);
        when(documentDao.search("<script>", null, 1, PAGE_SIZE))
                .thenReturn(List.of(document));

        List<Document> results = catalogService.search("<script>", null, 0, PAGE_SIZE);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).title()).isEqualTo(SCRIPT_TITLE);
    }

    @Test
    @DisplayName("page wraps search results with the matching total")
    void page_ReturnsItemsAndTotal() {
        Document document = document("DOC-002", "Lập trình Java");
        when(documentDao.search("java", "CNTT", 2, PAGE_SIZE))
                .thenReturn(List.of(document));
        when(documentDao.count("java", "CNTT")).thenReturn(11L);

        Page<Document> page = catalogService.page("java", "CNTT", 2, PAGE_SIZE);

        assertThat(page.items()).containsExactly(document);
        assertThat(page.page()).isEqualTo(2);
        assertThat(page.size()).isEqualTo(PAGE_SIZE);
        assertThat(page.total()).isEqualTo(11L);
    }

    @Test
    @DisplayName("a huge page and size are clamped so the offset cannot overflow")
    void page_WithHugePageAndSize_ClampsToUpperBounds() {
        when(documentDao.search(isNull(), isNull(), anyInt(), anyInt())).thenReturn(List.of());
        when(documentDao.count(isNull(), isNull())).thenReturn(0L);

        Page<Document> page = catalogService.page(null, null, Integer.MAX_VALUE, Integer.MAX_VALUE);

        assertThat(page.page()).isEqualTo(CatalogService.MAX_PAGE);
        assertThat(page.size()).isEqualTo(CatalogService.MAX_PAGE_SIZE);
        verify(documentDao).search(null, null, CatalogService.MAX_PAGE, CatalogService.MAX_PAGE_SIZE);
    }

    @Test
    @DisplayName("page with facets normalizes type and sort then uses the filtered DAO query")
    void page_WithFacets_UsesFilteredDaoQuery() {
        DocumentSearch filter = new DocumentSearch("java", "CNTT", "EBOOK", true,
                CatalogService.SORT_NEWEST);
        when(documentDao.search(filter, 2, PAGE_SIZE)).thenReturn(List.of());
        when(documentDao.count(filter)).thenReturn(4L);

        Page<Document> page = catalogService.page(" java ", "CNTT", " ebook ", true,
                " NEWEST ", 2, PAGE_SIZE);

        assertThat(page.total()).isEqualTo(4L);
        verify(documentDao).search(filter, 2, PAGE_SIZE);
        verify(documentDao).count(filter);
    }

    @Test
    @DisplayName("unknown type and sort fall back to the legacy title query")
    void page_WithUnknownFacets_FallsBackToDefaultQuery() {
        when(documentDao.search("java", null, 1, PAGE_SIZE)).thenReturn(List.of());
        when(documentDao.count("java", null)).thenReturn(0L);

        catalogService.page("java", null, "COMIC", false, "bogus", 1, PAGE_SIZE);

        verify(documentDao).search("java", null, 1, PAGE_SIZE);
        verify(documentDao).count("java", null);
    }

    @Test
    @DisplayName("find returns the DAO result for a valid id")
    void find_WithValidId_Delegates() {
        Document document = document("DOC-003", "Cấu trúc dữ liệu");
        when(documentDao.find("DOC-003")).thenReturn(Optional.of(document));

        Optional<Document> found = catalogService.find("DOC-003");

        assertThat(found).contains(document);
        verify(documentDao).find("DOC-003");
    }

    @Test
    @DisplayName("blank id never reaches the DAO")
    void find_WithBlankId_ReturnsEmpty() {
        assertThat(catalogService.find("  ")).isEmpty();
        verify(documentDao, org.mockito.Mockito.never()).find("  ");
    }

    private static Document document(String id, String title) {
        return new Document(id, title, "CNTT", "NXB Giáo dục", 2020,
                "005.1", "978-604-0-11111-1", 2, 5, null, "BOOK", "Nguyễn Nhật Ánh",
                "Mô tả ngắn");
    }
}
