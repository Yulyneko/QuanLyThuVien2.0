package quanlythuvien.web.servlet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.AuditDao;
import quanlythuvien.dao.FineDao;
import quanlythuvien.dao.DeskDao;
import quanlythuvien.dao.PersonDao;
import quanlythuvien.dao.ReaderCodeDao;
import quanlythuvien.dao.ReaderDao;
import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.DeskView;
import quanlythuvien.model.FineSummary;
import quanlythuvien.model.FineType;
import quanlythuvien.model.ReaderProfile;
import quanlythuvien.model.ReaderType;
import quanlythuvien.model.Role;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.AuditService;
import quanlythuvien.service.ClockProvider;
import quanlythuvien.service.DeskService;
import quanlythuvien.service.FineService;
import quanlythuvien.service.LibraryException;
import quanlythuvien.service.NotificationCenter;
import quanlythuvien.service.ReaderCodeService;
import quanlythuvien.service.ReaderService;
import quanlythuvien.service.fine.PerDayFineStrategy;
import quanlythuvien.web.SessionKeys;

import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("CheckoutServlet - service desk with persistent reader code")
class CheckoutServletTest {

    private static final String VIEW = CheckoutServlet.VIEW;
    private static final String CODE = "ABCD2345";
    private static final String ACTOR = "LIB1";

    private FakeDeskService deskService;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private RequestDispatcher dispatcher;
    private HttpSession session;
    private DeskView desk;

    @BeforeEach
    void setUp() {
        deskService = new FakeDeskService();
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        dispatcher = mock(RequestDispatcher.class);
        session = mock(HttpSession.class);
        desk = new DeskView(new ReaderProfile("P001", "reader1", "Nguyễn Văn A",
                null, null, "Hà Nội", "CARD-001", ReaderType.STUDENT,
                LocalDate.of(2024, 9, 1), true, null, 3),
                0, 3, List.of(), List.of(), null);
        deskService.view = desk;

        when(request.getRequestDispatcher(VIEW)).thenReturn(dispatcher);
        when(request.getContextPath()).thenReturn("/app");
        when(response.encodeRedirectURL(anyString())).thenAnswer(inv -> inv.getArgument(0));
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser(ACTOR, "Thủ thư", Role.LIBRARIAN));
    }

    @Test
    @DisplayName("GET without a session code shows the empty desk form")
    void get_NoSessionCode_ForwardsEmptyDesk() throws Exception {
        new StubCheckoutServlet(deskService).doGet(request, response);

        verify(dispatcher).forward(request, response);
        assertThat(deskService.lookups).isEmpty();
    }

    @Test
    @DisplayName("GET with a stored code reloads the reader account")
    void get_WithSessionCode_ShowsDesk() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(CheckoutServlet.SESSION_CODE)).thenReturn(CODE);

        new StubCheckoutServlet(deskService).doGet(request, response);

        assertThat(deskService.lookups).containsExactly(CODE);
        verify(request).setAttribute("code", CODE);
        verify(request).setAttribute("desk", desk);
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("POST lookup resolves the code, stores it in the session and shows the desk")
    void post_Lookup_StoresCodeAndShowsDesk() throws Exception {
        when(request.getParameter("action")).thenReturn("lookup");
        when(request.getParameter("code")).thenReturn(" abcd2345 ");
        when(request.getSession(true)).thenReturn(session);

        new StubCheckoutServlet(deskService).doPost(request, response);

        assertThat(deskService.lookups).containsExactly("abcd2345");
        verify(session).setAttribute(CheckoutServlet.SESSION_CODE, "abcd2345");
        verify(request).setAttribute("desk", desk);
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("POST lookup with an unknown code shows an error and clears the session code")
    void post_LookupUnknownCode_ShowsError() throws Exception {
        when(request.getParameter("action")).thenReturn("lookup");
        when(request.getParameter("code")).thenReturn("ZZZZ9999");
        when(request.getSession(false)).thenReturn(session);
        deskService.lookupFailure = new LibraryException("Mã độc giả không hợp lệ");

        new StubCheckoutServlet(deskService).doPost(request, response);

        verify(request).setAttribute("errorMessage", "Mã độc giả không hợp lệ");
        verify(request, atLeastOnce()).setAttribute("code", "ZZZZ9999");
        verify(session).removeAttribute(CheckoutServlet.SESSION_CODE);
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("POST handover passes ticked reservations and redirects back to the desk")
    void post_Handover_CreatesLoansAndRedirects() throws Exception {
        when(request.getParameter("action")).thenReturn("handover");
        when(request.getParameterValues("reservationId")).thenReturn(new String[]{"R1", "R2"});
        when(request.getSession(false)).thenReturn(session);
        when(request.getSession(true)).thenReturn(session);
        when(session.getAttribute(CheckoutServlet.SESSION_CODE)).thenReturn(CODE);
        deskService.loans = List.of("L1", "L2");

        new StubCheckoutServlet(deskService).doPost(request, response);

        assertThat(deskService.handoverReservations).containsExactly("R1", "R2");
        assertThat(deskService.handoverActor).isEqualTo(ACTOR);
        verify(session).setAttribute(LoanWeb.SESSION_FLASH, "Đã tạo phiếu mượn: L1, L2");
        verify(response).sendRedirect("/app/librarian/loans/checkout");
    }

    @Test
    @DisplayName("POST handover with no ticked reservation forwards the desk with an error")
    void post_HandoverRejected_ShowsError() throws Exception {
        when(request.getParameter("action")).thenReturn("handover");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(CheckoutServlet.SESSION_CODE)).thenReturn(CODE);
        deskService.handoverFailure = new LibraryException("Chưa chọn sách nào để giao");

        new StubCheckoutServlet(deskService).doPost(request, response);

        verify(request).setAttribute("errorMessage", "Chưa chọn sách nào để giao");
        verify(request).setAttribute("desk", desk);
        verify(dispatcher).forward(request, response);
        verify(response, never()).sendRedirect(anyString());
    }

    @Test
    @DisplayName("POST return reads the condition, receives the copy and reports fines")
    void post_Return_AssessesConditionAndRedirects() throws Exception {
        when(request.getParameter("action")).thenReturn("return");
        when(request.getParameter("loanId")).thenReturn(" L00000001 ");
        when(request.getParameter("damageLevel")).thenReturn("HEAVY");
        when(request.getSession(false)).thenReturn(session);
        when(request.getSession(true)).thenReturn(session);
        when(session.getAttribute(CheckoutServlet.SESSION_CODE)).thenReturn(CODE);
        deskService.fines = List.of(new FineSummary("F1", "L00000001", "P001",
                "Nguyễn Văn A", "CARD-001", FineType.DAMAGE, DamageLevel.HEAVY,
                new BigDecimal("50000"), 0, new BigDecimal("25000"), false, null, null, null));

        new StubCheckoutServlet(deskService).doPost(request, response);

        assertThat(deskService.returnLoanId).isEqualTo("L00000001");
        assertThat(deskService.returnDamage).isEqualTo(DamageLevel.HEAVY);
        assertThat(deskService.returnActor).isEqualTo(ACTOR);
        verify(session).setAttribute(LoanWeb.SESSION_FLASH,
                "Đã nhận trả phiếu L00000001 (1 khoản phạt)");
        verify(response).sendRedirect("/app/librarian/loans/checkout");
    }

    @Test
    @DisplayName("POST return with NONE passes a null damage level (intact copy)")
    void post_ReturnIntact_PassesNullDamage() throws Exception {
        when(request.getParameter("action")).thenReturn("return");
        when(request.getParameter("loanId")).thenReturn("L00000001");
        when(request.getParameter("damageLevel")).thenReturn("NONE");
        when(request.getSession(false)).thenReturn(session);
        when(request.getSession(true)).thenReturn(session);
        when(session.getAttribute(CheckoutServlet.SESSION_CODE)).thenReturn(CODE);

        new StubCheckoutServlet(deskService).doPost(request, response);

        assertThat(deskService.returnDamage).isNull();
        verify(session).setAttribute(LoanWeb.SESSION_FLASH, "Đã nhận trả phiếu L00000001");
        verify(response).sendRedirect("/app/librarian/loans/checkout");
    }

    @Test
    @DisplayName("POST return with an invalid condition is rejected at the desk")
    void post_ReturnInvalidDamage_ShowsError() throws Exception {
        when(request.getParameter("action")).thenReturn("return");
        when(request.getParameter("loanId")).thenReturn("L00000001");
        when(request.getParameter("damageLevel")).thenReturn("BROKEN");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(CheckoutServlet.SESSION_CODE)).thenReturn(CODE);

        new StubCheckoutServlet(deskService).doPost(request, response);

        verify(request).setAttribute("errorMessage", "Tình trạng sách không hợp lệ");
        assertThat(deskService.returnLoanId).isNull();
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("POST with an unknown action answers 400")
    void post_UnknownAction_SendsBadRequest() throws Exception {
        when(request.getParameter("action")).thenReturn("xoa");

        new StubCheckoutServlet(deskService).doPost(request, response);

        verify(response).sendError(HttpServletResponse.SC_BAD_REQUEST);
        assertThat(deskService.lookups).isEmpty();
    }

    @Test
    @DisplayName("POST borrow lends an available copy and redirects back to the desk")
    void post_Borrow_CreatesLoanAndRedirects() throws Exception {
        when(request.getParameter("action")).thenReturn("borrow");
        when(request.getParameter("copyId")).thenReturn(" CP001 ");
        when(request.getSession(false)).thenReturn(session);
        when(request.getSession(true)).thenReturn(session);
        when(session.getAttribute(CheckoutServlet.SESSION_CODE)).thenReturn(CODE);
        deskService.borrowLoanId = "L9";

        new StubCheckoutServlet(deskService).doPost(request, response);

        assertThat(deskService.borrowedCopyId).isEqualTo("CP001");
        assertThat(deskService.borrowActor).isEqualTo(ACTOR);
        verify(session).setAttribute(LoanWeb.SESSION_FLASH, "Đã tạo phiếu mượn: L9");
        verify(response).sendRedirect("/app/librarian/loans/checkout");
    }

    @Test
    @DisplayName("POST borrow rejected at the desk forwards with the error")
    void post_BorrowRejected_ShowsError() throws Exception {
        when(request.getParameter("action")).thenReturn("borrow");
        when(request.getParameter("copyId")).thenReturn("CP001");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(CheckoutServlet.SESSION_CODE)).thenReturn(CODE);
        deskService.borrowFailure = new LibraryException("Bản sao không sẵn sàng để mượn");

        new StubCheckoutServlet(deskService).doPost(request, response);

        verify(request).setAttribute("errorMessage", "Bản sao không sẵn sàng để mượn");
        verify(request).setAttribute("desk", desk);
        verify(dispatcher).forward(request, response);
        verify(response, never()).sendRedirect(anyString());
    }

    private static final class StubCheckoutServlet extends CheckoutServlet {
        private static final long serialVersionUID = 1L;
        private final transient DeskService desk;

        StubCheckoutServlet(DeskService desk) {
            this.desk = desk;
        }

        @Override
        protected DeskService deskService() {
            return desk;
        }
    }

    private static final class FakeDeskService extends DeskService {
        private DeskView view;
        private LibraryException lookupFailure;
        private LibraryException handoverFailure;
        private List<String> loans = List.of();
        private List<FineSummary> fines = List.of();
        private final List<String> lookups = new ArrayList<>();
        private List<String> handoverReservations = List.of();
        private String handoverActor;
        private String returnLoanId;
        private DamageLevel returnDamage;
        private String returnActor;
        private String borrowLoanId = "";
        private LibraryException borrowFailure;
        private String borrowedCopyId;
        private String borrowActor;

        FakeDeskService() {
            super(new ReaderCodeService(mock(ReaderCodeDao.class), ClockProvider.system()),
                    new ReaderService(mock(PersonDao.class), mock(ReaderDao.class),
                            ClockProvider.system()),
                    mock(DeskDao.class), ClockProvider.system(),
                    new FineService(mock(FineDao.class), new PerDayFineStrategy(),
                            ClockProvider.system(),
                            new AuditService(mock(AuditDao.class))),
                    NotificationCenter.create());
        }

        @Override
        public DeskView deskLookup(String rawCode) {
            lookups.add(rawCode);
            if (lookupFailure != null) {
                throw lookupFailure;
            }
            return view;
        }

        @Override
        public List<String> handoverReserved(String rawCode, List<String> reservationIds,
                                             String actorId) {
            if (handoverFailure != null) {
                throw handoverFailure;
            }
            handoverReservations = List.copyOf(reservationIds);
            handoverActor = actorId;
            return loans;
        }

        @Override
        public List<FineSummary> returnAtDesk(String rawCode, String loanId,
                                              DamageLevel damageLevel, String actorId) {
            returnLoanId = loanId;
            returnDamage = damageLevel;
            returnActor = actorId;
            return fines;
        }

        @Override
        public String borrowAtDesk(String rawCode, String copyId, String actorId) {
            if (borrowFailure != null) {
                throw borrowFailure;
            }
            borrowedCopyId = copyId;
            borrowActor = actorId;
            return borrowLoanId;
        }
    }
}
