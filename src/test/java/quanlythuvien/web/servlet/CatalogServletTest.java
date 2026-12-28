package quanlythuvien.web.servlet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.DashboardDao;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.DocumentDao;
import quanlythuvien.model.CatalogStats;
import quanlythuvien.model.Document;
import quanlythuvien.model.Role;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.CatalogService;
import quanlythuvien.service.DashboardService;
import quanlythuvien.web.SessionKeys;

import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Servlet wiring tests with mocked request/response and a fake DAO.
 */
@DisplayName("Catalog servlets - routing and view attributes")
class CatalogServletTest {

    private static final String LIST_VIEW = "/WEB-INF/views/catalog/list.jsp";
    private static final String DETAIL_VIEW = "/WEB-INF/views/catalog/detail.jsp";

    private DocumentDao documentDao;
    private CatalogService catalogService;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private RequestDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        documentDao = mock(DocumentDao.class);
        catalogService = new CatalogService(documentDao);
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        dispatcher = mock(RequestDispatcher.class);
    }

    @Test
    @DisplayName("catalog list forwards and normalizes page 0 to 1")
    void catalog_WithPageZero_NormalizesAndForwards() throws Exception {
        when(request.getParameter("q")).thenReturn("java");
        when(request.getParameter("category")).thenReturn("CNTT");
        when(request.getParameter("page")).thenReturn("0");
        StubCatalogServlet servlet = new StubCatalogServlet(catalogService);
        when(request.getRequestDispatcher(LIST_VIEW)).thenReturn(dispatcher);
        when(documentDao.search("java", "CNTT", 1, CatalogService.DEFAULT_PAGE_SIZE)).thenReturn(List.of());
        when(documentDao.count("java", "CNTT")).thenReturn(0L);
        when(documentDao.categories()).thenReturn(List.of());

        servlet.doGet(request, response);

        verify(request).setAttribute("totalPages", 1);
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("catalog clamps a page beyond the last page")
    void catalog_WithPageBeyondLast_ClampsToLastPage() throws Exception {
        when(request.getParameter("page")).thenReturn("99");
        StubCatalogServlet servlet = new StubCatalogServlet(catalogService);
        when(request.getRequestDispatcher(LIST_VIEW)).thenReturn(dispatcher);
        when(documentDao.search(null, null, 99, CatalogService.DEFAULT_PAGE_SIZE)).thenReturn(List.of());
        int lastPage = (int) ((15 + CatalogService.DEFAULT_PAGE_SIZE - 1) / CatalogService.DEFAULT_PAGE_SIZE);
        when(documentDao.count(null, null)).thenReturn(15L);
        when(documentDao.search(null, null, lastPage, CatalogService.DEFAULT_PAGE_SIZE)).thenReturn(List.of());
        when(documentDao.categories()).thenReturn(List.of());

        servlet.doGet(request, response);

        verify(request).setAttribute("totalPages", lastPage);
        verify(documentDao).search(null, null, lastPage, CatalogService.DEFAULT_PAGE_SIZE);
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("catalog list forwards the type, availability and sort filters")
    void catalog_WithFacets_SetsFilterAttributesAndQueriesDao() throws Exception {
        when(request.getParameter("docType")).thenReturn("ebook");
        when(request.getParameter("available")).thenReturn("1");
        when(request.getParameter("sort")).thenReturn("newest");
        StubCatalogServlet servlet = new StubCatalogServlet(catalogService);
        when(request.getRequestDispatcher(LIST_VIEW)).thenReturn(dispatcher);
        quanlythuvien.dao.DocumentSearch filter = new quanlythuvien.dao.DocumentSearch(
                null, null, "EBOOK", true, CatalogService.SORT_NEWEST);
        when(documentDao.search(filter, 1, CatalogService.DEFAULT_PAGE_SIZE)).thenReturn(List.of());
        when(documentDao.count(filter)).thenReturn(0L);
        when(documentDao.categories()).thenReturn(List.of());

        servlet.doGet(request, response);

        verify(request).setAttribute("selectedDocType", "EBOOK");
        verify(request).setAttribute("availableOnly", true);
        verify(request).setAttribute("selectedSort", CatalogService.SORT_NEWEST);
        verify(documentDao).search(filter, 1, CatalogService.DEFAULT_PAGE_SIZE);
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("detail without id answers 400")
    void detail_WithoutId_SendsBadRequest() throws Exception {
        StubDetailServlet servlet = new StubDetailServlet(catalogService);

        servlet.doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_BAD_REQUEST, "Thiếu mã tài liệu");
        verify(request, never()).getRequestDispatcher(DETAIL_VIEW);
    }

    @Test
    @DisplayName("unknown document answers 404")
    void detail_WithUnknownId_SendsNotFound() throws Exception {
        when(request.getParameter("id")).thenReturn("DOC-404");
        when(documentDao.find("DOC-404")).thenReturn(Optional.empty());
        StubDetailServlet servlet = new StubDetailServlet(catalogService);

        servlet.doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy tài liệu");
    }

    @Test
    @DisplayName("detail exposes the document and a safe ebook link")
    void detail_WithDocument_ForwardsWithSafeLink() throws Exception {
        Document document = new Document("DOC-001", "Java", "CNTT", "NXB GD", 2020,
                "005.1", "978-604-0-11111-1", 2, 4, "https://example.com/ebook.pdf", "BOOK",
                "Nguyễn Nhật Ánh", "Mô tả ngắn");
        when(request.getParameter("id")).thenReturn("DOC-001");
        when(request.getRequestDispatcher(DETAIL_VIEW)).thenReturn(dispatcher);
        when(documentDao.find("DOC-001")).thenReturn(Optional.of(document));
        StubDetailServlet servlet = new StubDetailServlet(catalogService);

        servlet.doGet(request, response);

        verify(request).setAttribute("document", document);
        verify(request).setAttribute("ebookLink", "https://example.com/ebook.pdf");
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("non-http ebook links are discarded")
    void safeEbookLink_WithUnsafeScheme_ReturnsNull() {
        assertThat(DocumentDetailServlet.safeEbookLink("javascript:alert(1)")).isNull();
        assertThat(DocumentDetailServlet.safeEbookLink("ftp://example.com/a.pdf")).isNull();
        assertThat(DocumentDetailServlet.safeEbookLink(null)).isNull();
        assertThat(DocumentDetailServlet.safeEbookLink("  HTTPS://example.com/a.pdf "))
                .isEqualTo("HTTPS://example.com/a.pdf");
    }

    @Test
    @DisplayName("dashboard exposes catalog stats and work-queue counters to librarians")
    void dashboard_SetsStats() throws Exception {
        givenSessionRole(Role.LIBRARIAN);
        when(request.getRequestDispatcher("/WEB-INF/views/dashboard.jsp")).thenReturn(dispatcher);
        when(documentDao.countDocuments()).thenReturn(12L);
        when(documentDao.countCopies()).thenReturn(30L);
        when(documentDao.countCategories()).thenReturn(4L);
        DashboardDao dashboardDao = mock(DashboardDao.class);
        when(dashboardDao.workQueue()).thenReturn(new DashboardDao.WorkQueue(6L, 1L, 2L, 1L));
        StubDashboardServlet servlet = new StubDashboardServlet(catalogService,
                new DashboardService(dashboardDao));

        servlet.doGet(request, response);

        verify(request).setAttribute("stats", new CatalogStats(12L, 30L, 4L));
        verify(request).setAttribute("workQueue", new DashboardDao.WorkQueue(6L, 1L, 2L, 1L));
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("dashboard returns 500 when the work queue cannot be read")
    void dashboard_WhenWorkQueueFails_SendsError() throws Exception {
        givenSessionRole(Role.ADMIN);
        DashboardDao dashboardDao = mock(DashboardDao.class);
        when(dashboardDao.workQueue()).thenThrow(new DataAccessException("no database", null));
        StubDashboardServlet servlet = new StubDashboardServlet(catalogService,
                new DashboardService(dashboardDao));

        servlet.doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        verify(request, never()).getRequestDispatcher("/WEB-INF/views/dashboard.jsp");
    }

    @Test
    @DisplayName("reader dashboard skips the work queue")
    void dashboard_Reader_DoesNotReadWorkQueue() throws Exception {
        givenSessionRole(Role.READER);
        when(request.getRequestDispatcher("/WEB-INF/views/dashboard.jsp")).thenReturn(dispatcher);
        when(documentDao.countDocuments()).thenReturn(12L);
        when(documentDao.countCopies()).thenReturn(30L);
        when(documentDao.countCategories()).thenReturn(4L);
        DashboardDao dashboardDao = mock(DashboardDao.class);
        StubDashboardServlet servlet = new StubDashboardServlet(catalogService,
                new DashboardService(dashboardDao));

        servlet.doGet(request, response);

        verify(request).setAttribute("stats", new CatalogStats(12L, 30L, 4L));
        verify(request, never()).setAttribute(org.mockito.ArgumentMatchers.eq("workQueue"),
                org.mockito.ArgumentMatchers.any());
        verify(dashboardDao, never()).workQueue();
        verify(dispatcher).forward(request, response);
    }

    private void givenSessionRole(Role role) {
        HttpSession session = mock(HttpSession.class);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser("p1", "Nguyen Van A", role));
    }

    private static final class StubCatalogServlet extends CatalogServlet {
        private static final long serialVersionUID = 1L;
        private final transient CatalogService service;

        StubCatalogServlet(CatalogService service) {
            this.service = service;
        }

        @Override
        protected CatalogService catalogService() {
            return service;
        }
    }

    private static final class StubDetailServlet extends DocumentDetailServlet {
        private static final long serialVersionUID = 1L;
        private final transient CatalogService service;

        StubDetailServlet(CatalogService service) {
            this.service = service;
        }

        @Override
        protected CatalogService catalogService() {
            return service;
        }
    }

    private static final class StubDashboardServlet extends DashboardServlet {
        private static final long serialVersionUID = 1L;
        private final transient CatalogService catalog;
        private final transient DashboardService workQueue;

        StubDashboardServlet(CatalogService catalog, DashboardService workQueue) {
            this.catalog = catalog;
            this.workQueue = workQueue;
        }

        @Override
        protected CatalogService catalogService() {
            return catalog;
        }

        @Override
        protected DashboardService dashboardService() {
            return workQueue;
        }
    }
}
