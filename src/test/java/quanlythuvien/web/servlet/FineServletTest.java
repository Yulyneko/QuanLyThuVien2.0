package quanlythuvien.web.servlet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.FineDao;
import quanlythuvien.model.FineSummary;
import quanlythuvien.model.FineType;
import quanlythuvien.model.Role;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.AuditService;
import quanlythuvien.service.ClockProvider;
import quanlythuvien.service.FineService;
import quanlythuvien.service.fine.PerDayFineStrategy;
import quanlythuvien.web.SessionKeys;

import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("FineServlet - fine detail page")
class FineServletTest {

    private static final String VIEW = FineServlet.DETAIL_VIEW;
    private static final String FINE_ID = "F4C2CF3AB";
    private static final String READER_ID = "P001";
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Instant NOW = Instant.parse("2026-12-06T05:00:00Z");

    private FineDao fineDao;
    private TestFineServlet servlet;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private RequestDispatcher dispatcher;
    private HttpSession session;

    @BeforeEach
    void setUp() {
        fineDao = mock(FineDao.class);
        AuditService auditService = new AuditService((connection, entry) -> { });
        FineService service = new FineService(fineDao, new PerDayFineStrategy(),
                ClockProvider.of(Clock.fixed(NOW, ZONE)), auditService);
        servlet = new TestFineServlet(service);
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        dispatcher = mock(RequestDispatcher.class);
        session = mock(HttpSession.class);

        when(request.getRequestDispatcher(VIEW)).thenReturn(dispatcher);
        when(request.getParameter("fineId")).thenReturn(FINE_ID);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser(READER_ID, "Nguyen Van A", Role.LIBRARIAN));
    }

    @Test
    @DisplayName("librarian detail forwards the fine and hides reader mode")
    void detail_LibrarianForwardsFine() throws Exception {
        FineSummary fine = fine(READER_ID);
        when(fineDao.find(FINE_ID)).thenReturn(Optional.of(fine));
        when(request.getServletPath()).thenReturn(FineServlet.LIBRARIAN_DETAIL_PATH);

        servlet.doGet(request, response);

        verify(request).setAttribute("fine", fine);
        verify(request).setAttribute("readerView", Boolean.FALSE);
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("reader detail of their own fine forwards in reader mode")
    void detail_ReaderOwnFine_Forwards() throws Exception {
        FineSummary fine = fine(READER_ID);
        when(fineDao.find(FINE_ID)).thenReturn(Optional.of(fine));
        when(request.getServletPath()).thenReturn(FineServlet.READER_DETAIL_PATH);
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser(READER_ID, "Nguyen Van A", Role.READER));

        servlet.doGet(request, response);

        verify(request).setAttribute("fine", fine);
        verify(request).setAttribute("readerView", Boolean.TRUE);
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("reader detail of another reader's fine answers 403")
    void detail_ReaderForeignFine_SendsForbidden() throws Exception {
        when(fineDao.find(FINE_ID)).thenReturn(Optional.of(fine("P999")));
        when(request.getServletPath()).thenReturn(FineServlet.READER_DETAIL_PATH);
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser(READER_ID, "Nguyen Van A", Role.READER));

        servlet.doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
        verify(request, never()).getRequestDispatcher(VIEW);
    }

    @Test
    @DisplayName("unknown fine answers 404")
    void detail_UnknownFine_SendsNotFound() throws Exception {
        when(fineDao.find(FINE_ID)).thenReturn(Optional.empty());
        when(request.getServletPath()).thenReturn(FineServlet.LIBRARIAN_DETAIL_PATH);

        servlet.doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_NOT_FOUND);
        verify(request, never()).getRequestDispatcher(VIEW);
    }

    @Test
    @DisplayName("blank fine id answers 400")
    void detail_BlankFineId_SendsBadRequest() throws Exception {
        when(request.getParameter("fineId")).thenReturn("  ");
        when(request.getServletPath()).thenReturn(FineServlet.LIBRARIAN_DETAIL_PATH);

        servlet.doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_BAD_REQUEST);
        assertThat(servlet.lookups).isEmpty();
    }

    @Test
    @DisplayName("detail without a session user answers 403")
    void detail_WithoutSessionUser_SendsForbidden() throws Exception {
        when(request.getSession(false)).thenReturn(null);
        when(request.getServletPath()).thenReturn(FineServlet.LIBRARIAN_DETAIL_PATH);

        servlet.doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
        verify(request, never()).getRequestDispatcher(VIEW);
    }

    private static FineSummary fine(String readerId) {
        return new FineSummary(FINE_ID, "L010", readerId, "Nguyen Van A", "DG001",
                FineType.OVERDUE, null, new BigDecimal("85000"), 7,
                new BigDecimal("2975.00"), false, (LocalDate) null, null, null);
    }

    private static final class TestFineServlet extends FineServlet {
        private static final long serialVersionUID = 1L;
        private final transient FineService service;
        private final transient List<String> lookups = new ArrayList<>();

        TestFineServlet(FineService service) {
            this.service = service;
        }

        @Override
        protected FineService fineService() {
            lookups.add("find");
            return service;
        }
    }
}
