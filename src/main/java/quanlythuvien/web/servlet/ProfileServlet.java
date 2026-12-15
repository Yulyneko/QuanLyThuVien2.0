package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.JdbcPersonDao;
import quanlythuvien.dao.JdbcReaderDao;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.ClockProvider;
import quanlythuvien.service.AuthService;
import quanlythuvien.service.LibraryException;
import quanlythuvien.service.PasswordService;
import quanlythuvien.service.QrTokenService;
import quanlythuvien.service.ReaderService;
import quanlythuvien.util.DatabaseConnection;
import quanlythuvien.web.SessionKeys;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.time.format.DateTimeFormatter;

/**
 * Self-service profile for a signed-in reader: card details, quota and one
 * page of loan history. The reader id comes from the session, never from the
 * query string, so a reader cannot open another reader's page.
 */
public class ProfileServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(ProfileServlet.class);

    static final String PATH = "/reader/profile";
    static final String VIEW = ProfileView.VIEW;

    private static final String PARAM_ACTION = "action";
    private static final String ACTION_ISSUE_QR = "issueQr";
    private static final String ACTION_CHANGE_PASSWORD = "changePassword";
    private static final String PARAM_CURRENT_PASSWORD = "currentPassword";
    private static final String PARAM_NEW_PASSWORD = "newPassword";
    private static final String PARAM_CONFIRM_PASSWORD = "confirmPassword";
    private static final String ATTR_PASSWORD_ERROR = "passwordError";
    private static final String ATTR_FLASH = "flashMessage";
    private static final String PURPOSE_CHECKOUT = "CHECKOUT";
    private static final String ATTR_SHOW_QR = "showQr";
    private static final String ATTR_QR_TOKEN = "qrToken";
    private static final String ATTR_QR_EXPIRES = "qrExpiresAt";
    private static final String ATTR_QR_ERROR = "qrError";
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    /**
     * Reader service for this request. Created per request so the servlet
     * holds no non-serializable state; tests override it.
     *
     * @return reader service backed by the pooled database
     */
    protected ReaderService readerService() {
        ConnectionProvider provider = () -> DatabaseConnection.getInstance().getConnection();
        return new ReaderService(new JdbcPersonDao(provider), new JdbcReaderDao(provider),
                ClockProvider.system());
    }

    /**
     * Token issuer for this request; tests override it.
     *
     * @return QR token service backed by the pooled database
     */
    protected QrTokenService qrTokenService() {
        return new QrTokenService();
    }

    /**
     * Password changer for this request; tests override it.
     *
     * @return password service backed by the pooled database
     */
    protected PasswordService passwordService() {
        ConnectionProvider provider = () -> DatabaseConnection.getInstance().getConnection();
        return new PasswordService(provider, new AuthService());
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        request.setAttribute(ATTR_SHOW_QR, Boolean.TRUE);
        forwardProfile(request, response, user);
    }

    /**
     * Issues a single-use checkout token for the signed-in reader. The reader
     * shows the eight characters to the librarian at the desk; the checker
     * screen consumes it.
     *
     * @param request  current request carrying the action parameter
     * @param response current response
     * @throws ServletException when forwarding fails
     * @throws IOException      when writing fails
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (ACTION_ISSUE_QR.equals(request.getParameter(PARAM_ACTION))) {
            issueCheckoutToken(request, user);
            request.setAttribute(ATTR_SHOW_QR, Boolean.TRUE);
        } else if (ACTION_CHANGE_PASSWORD.equals(request.getParameter(PARAM_ACTION))) {
            changePassword(request, user);
        } else {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        forwardProfile(request, response, user);
    }

    /**
     * Changes the password of the signed-in account after checking the current
     * one. A mismatch between the two new fields is rejected before the service
     * call so the reader does not lose their input.
     *
     * @param request current request
     * @param user    signed-in user
     */
    private void changePassword(HttpServletRequest request, SessionUser user) {
        String next = request.getParameter(PARAM_NEW_PASSWORD);
        String confirm = request.getParameter(PARAM_CONFIRM_PASSWORD);
        if (next != null && !next.equals(confirm)) {
            request.setAttribute(ATTR_PASSWORD_ERROR, "Mật khẩu xác nhận không khớp");
            return;
        }
        try {
            passwordService().change(user.getPersonId(),
                    request.getParameter(PARAM_CURRENT_PASSWORD), next);
            request.setAttribute(ATTR_FLASH, "Đã đổi mật khẩu");
        } catch (LibraryException e) {
            request.setAttribute(ATTR_PASSWORD_ERROR, e.getMessage());
        } catch (DataAccessException e) {
            log.error("Password change failed for {}", user.getPersonId(), e);
            request.setAttribute(ATTR_PASSWORD_ERROR, "Không đổi được mật khẩu, vui lòng thử lại");
        }
    }

    private void issueCheckoutToken(HttpServletRequest request, SessionUser user) {
        try {
            QrTokenService.IssuedToken issued =
                    qrTokenService().issue(user.getPersonId(), PURPOSE_CHECKOUT, null);
            if (issued == null) {
                request.setAttribute(ATTR_QR_ERROR, "Không tạo được mã mượn, vui lòng thử lại");
                return;
            }
            request.setAttribute(ATTR_QR_TOKEN, issued.token());
            request.setAttribute(ATTR_QR_EXPIRES, TIME_FORMAT.format(issued.expiresAt()));
        } catch (IllegalArgumentException e) {
            request.setAttribute(ATTR_QR_ERROR, e.getMessage());
        } catch (DataAccessException e) {
            log.error("Cannot issue a checkout token for {}", user.getPersonId(), e);
            request.setAttribute(ATTR_QR_ERROR, "Không tạo được mã mượn, vui lòng thử lại");
        }
    }

    private void forwardProfile(HttpServletRequest request, HttpServletResponse response,
                                SessionUser user)
            throws ServletException, IOException {
        try {
            boolean found = ProfileView.populate(request, readerService(), user.getPersonId(), PATH);
            if (!found) {
                log.warn("No reader profile for session user {}", user.getPersonId());
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Reader profile failed for {}", user.getPersonId(), e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private static SessionUser currentUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(SessionKeys.USER);
        return value instanceof SessionUser ? (SessionUser) value : null;
    }
}
