package quanlythuvien.web.servlet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import quanlythuvien.dao.CategoryDao;
import quanlythuvien.dao.CopyDao;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.DocumentDao;
import quanlythuvien.dao.DocumentWriteDao;
import quanlythuvien.dao.ReferenceDao;
import quanlythuvien.model.DocumentForm;
import quanlythuvien.model.OptionRef;
import quanlythuvien.model.Page;
import quanlythuvien.service.CatalogAdminService;
import quanlythuvien.service.CatalogService;

import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Servlet routing tests with mocked request/response and mocked DAOs.
 */
@DisplayName("DocumentFormServlet - librarian routes")
class DocumentFormServletTest {

    private static final String VIEW = DocumentFormServlet.VIEW;
    private static final String CONTEXT = "/quanlythuvien";
    private static final String LIST_URL = CONTEXT + "/librarian/documents";

    private DocumentDao documentDao;
    private DocumentWriteDao documentWriteDao;
    private CategoryDao categoryDao;
    private CopyDao copyDao;
    private ReferenceDao referenceDao;
    private CatalogService catalogService;
    private CatalogAdminService adminService;

    private HttpServletRequest request;
    private HttpServletResponse response;
    private RequestDispatcher dispatcher;
    private HttpSession session;

    @BeforeEach
    void setUp() {
        documentDao = mock(DocumentDao.class);
        documentWriteDao = mock(DocumentWriteDao.class);
        categoryDao = mock(CategoryDao.class);
        copyDao = mock(CopyDao.class);
        referenceDao = mock(ReferenceDao.class);
        catalogService = new CatalogService(documentDao);
        adminService = new CatalogAdminService(documentWriteDao, categoryDao, copyDao, referenceDao);

        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        dispatcher = mock(RequestDispatcher.class);
        session = mock(HttpSession.class);

        when(request.getRequestDispatcher(VIEW)).thenReturn(dispatcher);
        when(request.getContextPath()).thenReturn(CONTEXT);
        when(response.encodeRedirectURL(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        when(documentDao.search(null, null, 1, 20)).thenReturn(List.of());
        when(documentDao.count(null, null)).thenReturn(0L);
        when(categoryDao.findAll()).thenReturn(List.of());
        when(referenceDao.publishers()).thenReturn(List.of());
        when(referenceDao.loanPolicies()).thenReturn(List.of());
        when(copyDao.slots()).thenReturn(List.of());
    }

    @Test
    @DisplayName("GET renders the list and the empty form")
    void get_RendersListAndForm() throws Exception {
        servlet().doGet(request, response);

        verify(request).setAttribute(eq("documents"), eq(new Page<>(List.of(), 1, 20, 0L)));
        verify(request).setAttribute(eq("form"), any(DocumentForm.class));
        verify(request).setAttribute("totalPages", 1);
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("GET with edit id pre-fills the form")
    void get_WithEditId_PreFillsForm() throws Exception {
        DocumentForm form = new DocumentForm();
        form.setDocumentId("DOC1");
        when(request.getParameter("edit")).thenReturn("DOC1");
        when(documentWriteDao.findForm("DOC1")).thenReturn(Optional.of(form));

        servlet().doGet(request, response);

        verify(request).setAttribute("form", form);
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("GET exposes author options to the form")
    void get_ExposesAuthorOptions() throws Exception {
        List<OptionRef> authors = List.of(new OptionRef("AU1", "Nguyễn Nhật Ánh"));
        when(referenceDao.authors()).thenReturn(authors);

        servlet().doGet(request, response);

        verify(request).setAttribute("authors", authors);
    }

    @Test
    @DisplayName("POST passes the selected author ids to the service")
    void post_WithAuthors_PassesAuthorIds() throws Exception {
        stubValidDocumentParams();
        when(request.getParameterValues("authorIds")).thenReturn(new String[]{"AU1", "AU2"});
        when(request.getSession(true)).thenReturn(session);
        ArgumentCaptor<DocumentForm> captor = ArgumentCaptor.forClass(DocumentForm.class);
        when(documentWriteDao.create(captor.capture())).thenReturn("DOC9");

        servlet().doPost(request, response);

        assertThat(captor.getValue().getAuthorIds()).containsExactly("AU1", "AU2");
    }

    @Test
    @DisplayName("GET on the copy path answers 405")
    void get_OnCopyPath_SendsMethodNotAllowed() throws Exception {
        when(request.getPathInfo()).thenReturn("/copy");

        servlet().doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
    }

    @Test
    @DisplayName("POST creates a document and redirects with a flash message")
    void post_Create_RedirectsWithFlash() throws Exception {
        stubValidDocumentParams();
        when(documentWriteDao.create(any(DocumentForm.class))).thenReturn("DOC9");
        when(request.getSession(true)).thenReturn(session);

        servlet().doPost(request, response);

        verify(session).setAttribute("documentFlash", "Đã thêm tài liệu DOC9");
        verify(response).sendRedirect(LIST_URL);
    }

    @Test
    @DisplayName("POST with an id updates the document")
    void post_WithId_UpdatesDocument() throws Exception {
        stubValidDocumentParams();
        when(request.getParameter("id")).thenReturn("DOC1");
        when(documentWriteDao.findForm("DOC1")).thenReturn(Optional.of(new DocumentForm()));
        when(request.getSession(true)).thenReturn(session);

        servlet().doPost(request, response);

        verify(documentWriteDao).update(eq("DOC1"), any(DocumentForm.class));
        verify(session).setAttribute("documentFlash", "Đã cập nhật tài liệu DOC1");
        verify(response).sendRedirect(LIST_URL);
    }

    @Test
    @DisplayName("POST with an invalid price re-renders with the message and input")
    void post_WithInvalidPrice_ReRenders() throws Exception {
        stubValidDocumentParams();
        when(request.getParameter("price")).thenReturn("0");

        servlet().doPost(request, response);

        verify(request).setAttribute("errorMessage", "Giá phải lớn hơn 0");
        verify(request).setAttribute(eq("form"), any(DocumentForm.class));
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("POST on the copy path adds a copy and redirects")
    void post_Copy_RedirectsWithFlash() throws Exception {
        when(request.getPathInfo()).thenReturn("/copy");
        when(request.getParameter("documentId")).thenReturn("DOC1");
        when(request.getParameter("barcode")).thenReturn("BC-9");
        when(request.getParameter("slotId")).thenReturn("SL1");
        when(documentWriteDao.findForm("DOC1")).thenReturn(Optional.of(bookForm()));
        when(copyDao.addCopy("DOC1", "BC-9", "SL1")).thenReturn("CPY9");
        when(request.getSession(true)).thenReturn(session);

        servlet().doPost(request, response);

        verify(session).setAttribute("documentFlash", "Đã thêm bản sao CPY9");
        verify(response).sendRedirect(LIST_URL);
    }

    @Test
    @DisplayName("POST with a duplicate barcode re-renders and keeps the input")
    void post_CopyWithDuplicateBarcode_ReRenders() throws Exception {
        when(request.getPathInfo()).thenReturn("/copy");
        when(request.getParameter("documentId")).thenReturn("DOC1");
        when(request.getParameter("barcode")).thenReturn("BC-9");
        when(request.getParameter("slotId")).thenReturn("SL1");
        when(documentWriteDao.findForm("DOC1")).thenReturn(Optional.of(bookForm()));
        when(copyDao.addCopy("DOC1", "BC-9", "SL1")).thenThrow(new DataAccessException("insert",
                new SQLIntegrityConstraintViolationException(
                        "Duplicate entry 'BC-9' for key 'uq_copy_barcode'")));

        servlet().doPost(request, response);

        verify(request).setAttribute("errorMessage", "Mã vạch đã tồn tại");
        verify(request).setAttribute("copyBarcode", "BC-9");
        verify(request).setAttribute("copyDocumentId", "DOC1");
        verify(request).setAttribute("copySlotId", "SL1");
        verify(dispatcher).forward(request, response);
    }

    private static DocumentForm bookForm() {
        DocumentForm form = new DocumentForm();
        form.setDocType("BOOK");
        return form;
    }
    private void stubValidDocumentParams() {
        when(request.getParameter("title")).thenReturn("Lập trình Java");
        when(request.getParameter("docType")).thenReturn("BOOK");
        when(request.getParameter("categoryId")).thenReturn("CNTT");
        when(request.getParameter("publisherId")).thenReturn("P1");
        when(request.getParameter("publishYear")).thenReturn("2020");
        when(request.getParameter("price")).thenReturn("150000");
        when(request.getParameter("loanPolicyId")).thenReturn("LP1");
        when(request.getParameter("description")).thenReturn("Giáo trình");
        when(request.getParameter("isbn")).thenReturn("978-1");
        when(request.getParameter("pageCount")).thenReturn("320");
    }

    private DocumentFormServlet servlet() {
        return new StubDocumentFormServlet(catalogService, adminService);
    }

    private static final class StubDocumentFormServlet extends DocumentFormServlet {
        private static final long serialVersionUID = 1L;
        private final transient CatalogService catalogService;
        private final transient CatalogAdminService adminService;

        StubDocumentFormServlet(CatalogService catalogService, CatalogAdminService adminService) {
            this.catalogService = catalogService;
            this.adminService = adminService;
        }

        @Override
        protected CatalogService catalogService() {
            return catalogService;
        }

        @Override
        protected CatalogAdminService adminService() {
            return adminService;
        }
    }
}
