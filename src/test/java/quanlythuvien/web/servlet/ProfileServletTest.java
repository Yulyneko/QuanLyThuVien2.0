package quanlythuvien.web.servlet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.PersonDao;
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
import quanlythuvien.service.PasswordService;
import quanlythuvien.service.QrTokenService;
import quanlythuvien.service.ReaderService;
import quanlythuvien.web.SessionKeys;

import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
 * {@link ProfileView} attributes.
 */
@DisplayName("ProfileServlet - reader self profile")
class ProfileServletTest {

    private static final String VIEW = ProfileServlet.VIEW;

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
    @DisplayName("GET with a signed-in reader forwards the shared profile model")
    void get_WithSessionUser_ForwardsProfileModel() throws Exception {
        ReaderProfile reader = new ReaderProfile("PSN1", "sv01", "Nguyễn Văn A",
                "a@example.com", "0901234567", "Hà Nội", "CARD-001", ReaderType.STUDENT,
                LocalDate.of(2024, 9, 1), true, null, 3);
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
        verify(request).setAttribute("profilePath", ProfileServlet.PATH);
        verify(request).setAttribute("profileIdParam", Boolean.FALSE);
        verify(dispatcher).forward(request, response);
        verify(response, never()).sendError(anyInt());
    }

    @Test
    @DisplayName("POST issueQr gives the signed-in reader a single-use token")
    void post_IssueQr_SetsTokenAttributes() throws Exception {
        ReaderProfile reader = new ReaderProfile("PSN1", "sv01", "Nguyễn Văn A",
                "a@example.com", "0901234567", "Hà Nội", "CARD-001", ReaderType.STUDENT,
                LocalDate.of(2024, 9, 1), true, null, 3);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser("PSN1", "Nguyễn Văn A", Role.READER));
        when(request.getParameter("action")).thenReturn("issueQr");
        when(personDao.find("PSN1")).thenReturn(Optional.of(reader));

        FakeQrTokenService tokens = new FakeQrTokenService(
                new QrTokenService.IssuedToken("ABCD2345", LocalDateTime.of(2026, 12, 6, 12, 2)));
        new StubProfileServlet(readerService, tokens).doPost(request, response);

        verify(request).setAttribute("qrToken", "ABCD2345");
        verify(request).setAttribute("qrExpiresAt", "12:02:00");
        verify(request).setAttribute("showQr", Boolean.TRUE);
        verify(dispatcher).forward(request, response);
        verify(response, never()).sendError(anyInt());
    }

    @Test
    @DisplayName("POST with an unknown action answers 400 and issues nothing")
    void post_UnknownAction_SendsBadRequest() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser("PSN1", "Nguyễn Văn A", Role.READER));
        when(request.getParameter("action")).thenReturn("xoaHet");

        new StubProfileServlet(readerService).doPost(request, response);

        verify(response).sendError(HttpServletResponse.SC_BAD_REQUEST);
        verify(request, never()).setAttribute(eq("qrToken"), anyString());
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
        when(personDao.find("PSN1")).thenReturn(Optional.of(new ReaderProfile("PSN1", "sv01",
                "Nguyễn Văn A", "a@example.com", "0901234567", "Hà Nội", "CARD-001",
                ReaderType.STUDENT, LocalDate.of(2024, 9, 1), true, null, 3)));

        FakePasswordService passwords = new FakePasswordService();
        new StubProfileServlet(readerService, new QrTokenService(), passwords)
                .doPost(request, response);

        assertThat(passwords.calls()).containsExactly("PSN1:old-secret:new-secret-1");
        verify(request).setAttribute("flashMessage", "Đã đổi mật khẩu");
        verify(dispatcher).forward(request, response);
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
        new StubProfileServlet(readerService, new QrTokenService(), passwords)
                .doPost(request, response);

        assertThat(passwords.calls()).isEmpty();
        verify(request).setAttribute("passwordError", "Mật khẩu xác nhận không khớp");
    }

    private static final class StubProfileServlet extends ProfileServlet {
        private static final long serialVersionUID = 1L;
        private final transient ReaderService service;
        private final transient QrTokenService tokens;
        private final transient PasswordService passwords;

        StubProfileServlet(ReaderService service) {
            this(service, new QrTokenService(), new FakePasswordService());
        }

        StubProfileServlet(ReaderService service, QrTokenService tokens) {
            this(service, tokens, new FakePasswordService());
        }

        StubProfileServlet(ReaderService service, QrTokenService tokens, PasswordService passwords) {
            this.service = service;
            this.tokens = tokens;
            this.passwords = passwords;
        }

        @Override
        protected ReaderService readerService() {
            return service;
        }

        @Override
        protected QrTokenService qrTokenService() {
            return tokens;
        }

        @Override
        protected PasswordService passwordService() {
            return passwords;
        }
    }

    private static final class FakePasswordService extends PasswordService {

        private final List<String> calls = new ArrayList<>();

        FakePasswordService() {
            super(() -> null, new AuthService());
        }

        @Override
        public void change(String personId, String currentPassword, String newPassword) {
            calls.add(personId + ":" + currentPassword + ":" + newPassword);
        }

        List<String> calls() {
            return calls;
        }
    }

    private static final class FakeQrTokenService extends QrTokenService {
        private final IssuedToken issued;

        FakeQrTokenService(IssuedToken issued) {
            this.issued = issued;
        }

        @Override
        public IssuedToken issue(String personId, String purpose, String copyId) {
            return issued;
        }
    }
}
