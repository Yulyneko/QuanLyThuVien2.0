package quanlythuvien.web.servlet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.PersonDao;
import quanlythuvien.dao.ReaderDao;
import quanlythuvien.model.Page;
import quanlythuvien.model.ReaderForm;
import quanlythuvien.model.ReaderProfile;
import quanlythuvien.model.ReaderType;
import quanlythuvien.service.ClockProvider;
import quanlythuvien.service.ReaderService;
import quanlythuvien.web.SessionRegistry;

import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Servlet routing tests with mocked request/response and mocked DAOs, in the
 * style of {@code DocumentFormServletTest}.
 */
@DisplayName("ReaderServlet - librarian reader routes")
class ReaderServletTest {

    private static final String CONTEXT = "/quanlythuvien";
    private static final String LIST_URL = CONTEXT + "/librarian/readers";
    private static final String LIST_VIEW = ReaderServlet.VIEW_LIST;
    private static final String FORM_VIEW = ReaderServlet.VIEW_FORM;

    private PersonDao personDao;
    private ReaderDao readerDao;
    private ReaderService readerService;

    private HttpServletRequest request;
    private HttpServletResponse response;
    private RequestDispatcher dispatcher;
    private HttpSession session;

    @BeforeEach
    void setUp() {
        personDao = mock(PersonDao.class);
        readerDao = mock(ReaderDao.class);
        readerService = new ReaderService(personDao, readerDao, ClockProvider.system());

        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        dispatcher = mock(RequestDispatcher.class);
        session = mock(HttpSession.class);

        when(request.getContextPath()).thenReturn(CONTEXT);
        when(response.encodeRedirectURL(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(personDao.search(any(), anyInt(), anyInt())).thenReturn(List.of());
        when(personDao.count(any())).thenReturn(0L);
    }

    @Test
    @DisplayName("GET list forwards with the page model")
    void get_List_ForwardsWithPageModel() throws Exception {
        ReaderProfile reader = profile();
        when(personDao.search(null, 1, ReaderService.DEFAULT_PAGE_SIZE))
                .thenReturn(List.of(reader));
        when(personDao.count(null)).thenReturn(21L);
        when(request.getRequestDispatcher(LIST_VIEW)).thenReturn(dispatcher);

        new StubReaderServlet(readerService).doGet(request, response);

        verify(request).setAttribute(eq("readers"),
                eq(new Page<>(List.of(reader), 1, ReaderService.DEFAULT_PAGE_SIZE, 21L)));
        verify(request).setAttribute("pageNumber", 1);
        verify(request).setAttribute("totalPages", 2);
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("POST create redirects with the context path (R21 smoke pin)")
    void post_Create_RedirectsWithContextPath() throws Exception {
        stubCreateParams();
        when(readerDao.create(any(ReaderForm.class), anyInt())).thenReturn("PSN9");
        when(request.getSession(true)).thenReturn(session);

        new StubReaderServlet(readerService).doPost(request, response);

        verify(session).setAttribute("readerFlash", "Đã thêm độc giả PSN9");
        verify(response).sendRedirect(LIST_URL);
    }

    @Test
    @DisplayName("POST create with a rejected form forwards with the error attribute")
    void post_CreateWithLibraryException_ForwardsWithError() throws Exception {
        when(request.getParameter("fullName")).thenReturn("   ");
        when(request.getRequestDispatcher(FORM_VIEW)).thenReturn(dispatcher);

        new StubReaderServlet(readerService).doPost(request, response);

        verify(request).setAttribute("errorMessage", "Họ tên không được để trống");
        verify(request).setAttribute(eq("form"), any(ReaderForm.class));
        verify(dispatcher).forward(request, response);
        verify(response, never()).sendRedirect(anyString());
    }

    @Test
    @DisplayName("POST lock without an id answers 400")
    void post_WithoutId_SendsBadRequest() throws Exception {
        when(request.getPathInfo()).thenReturn("/lock");

        new StubReaderServlet(readerService).doPost(request, response);

        verify(response).sendError(HttpServletResponse.SC_BAD_REQUEST);
        verify(readerDao, never()).setActive(anyString(), anyBoolean(), any());
    }

    @Test
    @DisplayName("POST lock invalidates the reader's active session")
    void post_Lock_InvalidatesReaderSession() throws Exception {
        HttpSession readerSession = mock(HttpSession.class);
        SessionRegistry.register("PSN1", readerSession);
        when(request.getPathInfo()).thenReturn("/lock");
        when(request.getParameter("id")).thenReturn("PSN1");
        when(request.getParameter("locked")).thenReturn("true");
        when(personDao.find("PSN1")).thenReturn(Optional.of(profile()));
        when(request.getSession(true)).thenReturn(session);

        new StubReaderServlet(readerService).doPost(request, response);

        verify(readerDao).setActive("PSN1", false, null);
        verify(readerSession).invalidate();
        verify(session).setAttribute("readerFlash", "Đã khoá thẻ độc giả PSN1");
        verify(response).sendRedirect(LIST_URL);
    }

    @Test
    @DisplayName("GET list with a page beyond the last page re-reads the last page")
    void get_ListWithHugePage_ClampsToLastPage() throws Exception {
        when(request.getParameter("page")).thenReturn("2147483647");
        when(personDao.count(null)).thenReturn(21L);
        when(personDao.search(null, 2, ReaderService.DEFAULT_PAGE_SIZE))
                .thenReturn(List.of(profile()));
        when(request.getRequestDispatcher(LIST_VIEW)).thenReturn(dispatcher);

        new StubReaderServlet(readerService).doGet(request, response);

        verify(request).setAttribute("pageNumber", 2);
        verify(request).setAttribute("totalPages", 2);
        verify(dispatcher).forward(request, response);
    }

    private void stubCreateParams() {
        when(request.getParameter("username")).thenReturn("sv01");
        when(request.getParameter("password")).thenReturn("matkhau123");
        when(request.getParameter("fullName")).thenReturn("Nguyễn Văn A");
        when(request.getParameter("email")).thenReturn("a@example.com");
        when(request.getParameter("phone")).thenReturn("0901234567");
        when(request.getParameter("address")).thenReturn("Hà Nội");
        when(request.getParameter("cardNumber")).thenReturn("CARD-001");
        when(request.getParameter("readerType")).thenReturn("STUDENT");
        when(request.getParameter("membershipDate")).thenReturn("2024-09-01");
        when(request.getParameter("activePresent")).thenReturn("1");
        when(request.getParameter("active")).thenReturn("true");
    }

    private static ReaderProfile profile() {
        return new ReaderProfile("PSN1", "sv01", "Nguyễn Văn A", "a@example.com",
                "0901234567", "Hà Nội", "CARD-001", ReaderType.STUDENT,
                LocalDate.of(2024, 9, 1), true, null, 3);
    }

    private static final class StubReaderServlet extends ReaderServlet {
        private static final long serialVersionUID = 1L;
        private final transient ReaderService service;

        StubReaderServlet(ReaderService service) {
            this.service = service;
        }

        @Override
        protected ReaderService readerService() {
            return service;
        }
    }
}
