package quanlythuvien.web.servlet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.PersonDao;
import quanlythuvien.dao.ReaderCodeDao;
import quanlythuvien.dao.ReaderDao;
import quanlythuvien.model.LoanHistory;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.Page;
import quanlythuvien.model.ReaderProfile;
import quanlythuvien.model.ReaderType;
import quanlythuvien.model.Role;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.AuthService;
import quanlythuvien.service.ClockProvider;
import quanlythuvien.service.LibraryException;
import quanlythuvien.service.PasswordService;
import quanlythuvien.service.ReaderCodeService;
import quanlythuvien.service.ReaderService;
import quanlythuvien.web.SessionKeys;
import quanlythuvien.web.SessionRegistry;

import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Self-service profile routing: session gate first, then the shared
 * {@link ProfileView} attributes and the persistent reader code.
 */
@DisplayName("ProfileServlet - reader self profile")
class ProfileServletTest {

    private static final String VIEW = ProfileServlet.VIEW;
    private static final String CODE = "ABCD2345";

    private PersonDao personDao;
    private ReaderDao readerDao;
    private ReaderService readerService;
    private ReaderProfile reader;

    private HttpServletRequest request;
    private HttpServletResponse response;
    private RequestDispatcher dispatcher;
    private HttpSession session;

    @BeforeEach
    void setUp() {
        personDao = mock(PersonDao.class);
        readerDao = mock(ReaderDao.class);
        readerService = new ReaderService(personDao, readerDao, ClockProvider.system());
        reader = new ReaderProfile("PSN1", "sv01", "Nguyễn Văn A",
                "a@example.com", "0901234567", "Hà Nội", "CARD-001", ReaderType.STUDENT,
                LocalDate.of(2024, 9, 1), true, null, 3);

        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        dispatcher = mock(RequestDispatcher.class);
        session = mock(HttpSession.class);

        when(request.getRequestDispatcher(VIEW)).thenReturn(dispatcher);
        when(readerDao.history(anyString(), anyInt(), anyInt())).thenReturn(List.of());
        when(readerDao.countHistory(anyString())).thenReturn(0L);
        when(readerDao.activeLoanCount(anyString())).thenReturn(0);
    }

    @Test
    @DisplayName("GET without a session user answers 403 and never forwards")
    void get_WithoutSessionUser_SendsForbidden() throws Exception {
        when(request.getSession(false)).thenReturn(null);

        new StubProfileServlet(readerService).doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
        verify(request, never()).getRequestDispatcher(VIEW);
    }

    @Test
    @DisplayName("GET with a non-user session attribute answers 403")
    void get_WithForeignSessionAttribute_SendsForbidden() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionKeys.USER)).thenReturn("khong-phai-user");

        new StubProfileServlet(readerService).doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
        verify(request, never()).getRequestDispatcher(VIEW);
    }

    @Test
    @DisplayName("GET with a signed-in reader forwards the profile model and code")
    void get_WithSessionUser_ForwardsProfileModel() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser("PSN1", "Nguyễn Văn A", Role.READER));
        when(personDao.find("PSN1")).thenReturn(Optional.of(reader));
        when(readerDao.history(eq("PSN1"), anyInt(), anyInt())).thenReturn(List.of(
                new LoanHistory("L-1", "Lập trình Java", LocalDate.of(2026, 1, 1),
                        LocalDate.of(2026, 1, 15), null, LoanStatus.BORROWED)));
        when(readerDao.countHistory("PSN1")).thenReturn(1L);

        new StubProfileServlet(readerService).doGet(request, response);

        verify(request).setAttribute("profile", reader);
        verify(request).setAttribute("history",
                new Page<>(List.of(
                        new LoanHistory("L-1", "Lập trình Java", LocalDate.of(2026, 1, 1),
                                LocalDate.of(2026, 1, 15), null, LoanStatus.BORROWED)),
                        1, ReaderService.DEFAULT_PAGE_SIZE, 1L));
        verify(request).setAttribute("readerCode", CODE);
        verify(request).setAttribute("profilePath", ProfileServlet.PATH);
        verify(request).setAttribute("profileIdParam", Boolean.FALSE);
        verify(dispatcher).forward(request, response);
        verify(response, never()).sendError(anyInt());
    }

    @Test
    @DisplayName("POST changeCode replaces the code once and reports success")
    void post_ChangeCode_ReplacesCode() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser("PSN1", "Nguyễn Văn A", Role.READER));
        when(request.getParameter("action")).thenReturn("changeCode");
        when(personDao.find("PSN1")).thenReturn(Optional.of(reader));
        FakeReaderCodeService codes = new FakeReaderCodeService(CODE);

        new StubProfileServlet(readerService, codes).doPost(request, response);

        assertThat(codes.changed()).containsExactly("PSN1");
        verify(request).setAttribute("flashMessage", "Đã đổi mã độc giả");
        verify(request).setAttribute("readerCode", CODE);
        verify(dispatcher).forward(request, response);
        verify(response, never()).sendError(anyInt());
    }

    @Test
    @DisplayName("POST changeCode a second time in one day shows the daily limit error")
    void post_ChangeCodeTwice_ShowsError() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser("PSN1", "Nguyễn Văn A", Role.READER));
        when(request.getParameter("action")).thenReturn("changeCode");
        when(personDao.find("PSN1")).thenReturn(Optional.of(reader));
        FakeReaderCodeService codes = new FakeReaderCodeService(CODE);
        codes.reject = "Hôm nay bạn đã đổi mã độc giả rồi, ngày mai có thể đổi tiếp";

        new StubProfileServlet(readerService, codes).doPost(request, response);

        verify(request).setAttribute("codeError", codes.reject);
        verify(request).setAttribute("readerCode", CODE);
        verify(request, never()).setAttribute("flashMessage", "Đã đổi mã độc giả");
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("POST with an unknown action answers 400 and changes nothing")
    void post_UnknownAction_SendsBadRequest() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser("PSN1", "Nguyễn Văn A", Role.READER));
        when(request.getParameter("action")).thenReturn("xoaHet");
        FakeReaderCodeService codes = new FakeReaderCodeService(CODE);

        new StubProfileServlet(readerService, codes).doPost(request, response);

        verify(response).sendError(HttpServletResponse.SC_BAD_REQUEST);
        assertThat(codes.changed()).isEmpty();
        verify(request, never()).setAttribute(eq("readerCode"), anyString());
    }

    @Test
    @DisplayName("POST changePassword updates the signed-in account")
    void post_ChangePassword_UpdatesAccount() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser("PSN1", "Nguyễn Văn A", Role.READER));
        when(request.getParameter("action")).thenReturn("changePassword");
        when(request.getParameter("currentPassword")).thenReturn("old-secret");
        when(request.getParameter("newPassword")).thenReturn("new-secret-1");
        when(request.getParameter("confirmPassword")).thenReturn("new-secret-1");
        when(request.getContextPath()).thenReturn("/quanlythuvien");
        when(personDao.find("PSN1")).thenReturn(Optional.of(reader));
        SessionRegistry.register("PSN1", session);

        FakePasswordService passwords = new FakePasswordService();
        new StubProfileServlet(readerService, new FakeReaderCodeService(CODE), passwords)
                .doPost(request, response);

        assertThat(passwords.calls()).containsExactly("PSN1:old-secret:new-secret-1");
        verify(session).invalidate();
        verify(response).sendRedirect("/quanlythuvien/login");
        verify(dispatcher, never()).forward(request, response);
    }

    @Test
    @DisplayName("POST changePassword with a mismatched confirmation never reaches the service")
    void post_ChangePasswordMismatch_ShowsError() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser("PSN1", "Nguyễn Văn A", Role.READER));
        when(request.getParameter("action")).thenReturn("changePassword");
        when(request.getParameter("newPassword")).thenReturn("new-secret-1");
        when(request.getParameter("confirmPassword")).thenReturn("new-secret-2");

        FakePasswordService passwords = new FakePasswordService();
        new StubProfileServlet(readerService, new FakeReaderCodeService(CODE), passwords)
                .doPost(request, response);

        assertThat(passwords.calls()).isEmpty();
        verify(request).setAttribute("passwordError", "Mật khẩu xác nhận không khớp");
    }

    private static final class StubProfileServlet extends ProfileServlet {
        private static final long serialVersionUID = 1L;
        private final transient ReaderService service;
        private final transient ReaderCodeService codes;
        private final transient PasswordService passwords;

        StubProfileServlet(ReaderService service) {
            this(service, new FakeReaderCodeService(CODE), new FakePasswordService());
        }

        StubProfileServlet(ReaderService service, ReaderCodeService codes) {
            this(service, codes, new FakePasswordService());
        }

        StubProfileServlet(ReaderService service, ReaderCodeService codes,
                           PasswordService passwords) {
            this.service = service;
            this.codes = codes;
            this.passwords = passwords;
        }

        @Override
        protected ReaderService readerService() {
            return service;
        }

        @Override
        protected ReaderCodeService readerCodeService() {
            return codes;
        }

        @Override
        protected PasswordService passwordService() {
            return passwords;
        }
    }

    private static final class FakeReaderCodeService extends ReaderCodeService {
        private final String code;
        private final List<String> changed = new ArrayList<>();
        private String reject;

        FakeReaderCodeService(String code) {
            super(mock(ReaderCodeDao.class), ClockProvider.system());
            this.code = code;
        }

        @Override
        public String getOrCreate(String personId) {
            return code;
        }

        @Override
        public String change(String personId) {
            if (reject != null) {
                throw new LibraryException(reject);
            }
            changed.add(personId);
            return code;
        }

        List<String> changed() {
            return changed;
        }
    }

    private static final class FakePasswordService extends PasswordService {

        private final List<String> calls = new ArrayList<>();

        FakePasswordService() {
            super(() -> null, new AuthService(() -> null));
        }

        @Override
        public void change(String personId, String currentPassword, String newPassword) {
            calls.add(personId + ":" + currentPassword + ":" + newPassword);
        }

        List<String> calls() {
            return calls;
        }
    }
}
