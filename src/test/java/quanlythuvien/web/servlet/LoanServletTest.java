package quanlythuvien.web.servlet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.FineSummary;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.LoanSummary;
import quanlythuvien.model.Role;
import quanlythuvien.model.SessionUser;
import quanlythuvien.web.SessionKeys;

import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("LoanServlet - loan detail page for librarian and reader")
class LoanServletTest {

    private static final String VIEW = LoanServlet.DETAIL_VIEW;
    private static final String READER_ID = "P001";
    private static final String LOAN_ID = "L00000001";

    private TestLoanServlet servlet;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private RequestDispatcher dispatcher;
    private HttpSession session;

    @BeforeEach
    void setUp() {
        servlet = new TestLoanServlet();
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        dispatcher = mock(RequestDispatcher.class);
        session = mock(HttpSession.class);

        when(request.getRequestDispatcher(VIEW)).thenReturn(dispatcher);
        when(request.getParameter("loanId")).thenReturn(LOAN_ID);
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser(READER_ID, "Nguyễn Văn A", Role.READER));
    }

    @Test
    @DisplayName("detail without a session user answers 403")
    void detail_WithoutSessionUser_SendsForbidden() throws Exception {
        when(request.getServletPath()).thenReturn(LoanServlet.LIBRARIAN_DETAIL_PATH);
        when(request.getSession(false)).thenReturn(null);

        servlet.doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
        verify(request, never()).getRequestDispatcher(VIEW);
    }

    @Test
    @DisplayName("detail without a loan id answers 400")
    void detail_WithoutLoanId_SendsBadRequest() throws Exception {
        when(request.getServletPath()).thenReturn(LoanServlet.LIBRARIAN_DETAIL_PATH);
        when(request.getSession(false)).thenReturn(session);
        when(request.getParameter("loanId")).thenReturn("  ");

        servlet.doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_BAD_REQUEST);
    }

    @Test
    @DisplayName("detail of an unknown loan answers 404")
    void detail_UnknownLoan_SendsNotFound() throws Exception {
        when(request.getServletPath()).thenReturn(LoanServlet.LIBRARIAN_DETAIL_PATH);
        when(request.getSession(false)).thenReturn(session);

        servlet.doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    @Test
    @DisplayName("librarian detail forwards the loan and its fines")
    void detail_Librarian_ForwardsLoanAndFines() throws Exception {
        LoanSummary loan = loan(READER_ID);
        servlet.loan = Optional.of(loan);
        when(request.getServletPath()).thenReturn(LoanServlet.LIBRARIAN_DETAIL_PATH);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser("LIB1", "Thủ thư", Role.LIBRARIAN));

        servlet.doGet(request, response);

        verify(request).setAttribute("loan", loan);
        verify(request).setAttribute("fines", List.of());
        verify(request).setAttribute("readerView", Boolean.FALSE);
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("reader detail of own loan forwards with the reader view flag")
    void detail_ReaderOwnLoan_Forwards() throws Exception {
        LoanSummary loan = loan(READER_ID);
        servlet.loan = Optional.of(loan);
        when(request.getServletPath()).thenReturn(LoanServlet.READER_DETAIL_PATH);
        when(request.getSession(false)).thenReturn(session);

        servlet.doGet(request, response);

        verify(request).setAttribute("loan", loan);
        verify(request).setAttribute("fines", List.of());
        verify(request).setAttribute("readerView", Boolean.TRUE);
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("reader detail of another reader's loan answers 403")
    void detail_ReaderOtherLoan_SendsForbidden() throws Exception {
        servlet.loan = Optional.of(loan("P999"));
        when(request.getServletPath()).thenReturn(LoanServlet.READER_DETAIL_PATH);
        when(request.getSession(false)).thenReturn(session);

        servlet.doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
        assertThat(servlet.fineLookups).isEmpty();
        verify(request, never()).getRequestDispatcher(VIEW);
    }

    private static LoanSummary loan(String readerId) {
        return new LoanSummary(LOAN_ID, readerId, "Nguyễn Văn A", "CARD-001", "CP1",
                "BC-001", "Lập trình Java", LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 15), null, LoanStatus.BORROWED);
    }

    private static final class TestLoanServlet extends LoanServlet {
        private static final long serialVersionUID = 1L;
        private transient Optional<LoanSummary> loan = Optional.empty();
        private final transient List<String> fineLookups = new ArrayList<>();

        @Override
        protected Optional<LoanSummary> findLoan(String loanId) {
            return loan;
        }

        @Override
        protected List<FineSummary> finesForLoan(String loanId) {
            fineLookups.add(loanId);
            return List.of();
        }
    }
}
