package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.JdbcPersonDao;
import quanlythuvien.dao.JdbcReaderCodeDao;
import quanlythuvien.dao.JdbcReaderDao;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.AuthService;
import quanlythuvien.service.ClockProvider;
import quanlythuvien.service.LibraryException;
import quanlythuvien.service.PasswordService;
import quanlythuvien.service.ReaderCodeService;
import quanlythuvien.service.ReaderService;
import quanlythuvien.util.DatabaseConnection;
import quanlythuvien.web.SessionKeys;
import quanlythuvien.web.SessionRegistry;
import quanlythuvien.web.WebPaths;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;

/**
 * Self-service profile for a signed-in reader: card details, quota, the
 * persistent 8-character reader code, one daily code change and one page of
 * loan history. The reader id comes from the session, never from the query
 * string, so a reader cannot open another reader's page.
 */
public class ProfileServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(ProfileServlet.class);

    static final String PATH = "/reader/profile";
    static final String VIEW = ProfileView.VIEW;
    static final String ATTR_CODE = "readerCode";
    static final String ATTR_CODE_ERROR = "codeError";

    private static final String PARAM_ACTION = "action";
    private static final String ACTION_CHANGE_CODE = "changeCode";
    private static final String ACTION_CHANGE_PASSWORD = "changePassword";
    private static final String PARAM_CURRENT_PASSWORD = "currentPassword";
    private static final String PARAM_NEW_PASSWORD = "newPassword";
    private static final String PARAM_CONFIRM_PASSWORD = "confirmPassword";
    private static final String ATTR_PASSWORD_ERROR = "passwordError";
    private static final String ATTR_FLASH = "flashMessage";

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
     * Reader code service for this request; tests override it.
     *
     * @return reader code service backed by the pooled database
     */
    protected ReaderCodeService readerCodeService() {
        ConnectionProvider provider = () -> DatabaseConnection.getInstance().getConnection();
        return new ReaderCodeService(new JdbcReaderCodeDao(provider), ClockProvider.system());
    }

    /**
     * Password changer for this request; tests override it.
     *
     * @return password service backed by the pooled database
     */
    protected PasswordService passwordService() {
        ConnectionProvider provider = () -> DatabaseConnection.getInstance().getConnection();
        return new PasswordService(provider, new AuthService(provider));
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        forwardProfile(request, response, user);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String action = request.getParameter(PARAM_ACTION);
        if (ACTION_CHANGE_CODE.equals(action)) {
            changeCode(request, user);
        } else if (ACTION_CHANGE_PASSWORD.equals(action)) {
            if (changePassword(request, user)) {
                response.sendRedirect(request.getContextPath() + WebPaths.LOGIN);
                return;
            }
        } else {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        forwardProfile(request, response, user);
    }

    /**
     * Replaces the reader's code once per calendar day; the old code stops
     * working immediately.
     *
     * @param request current request
     * @param user    signed-in reader
     */
    private void changeCode(HttpServletRequest request, SessionUser user) {
        try {
            readerCodeService().change(user.getPersonId());
            request.setAttribute(ATTR_FLASH, "Đã đổi mã độc giả");
        } catch (LibraryException e) {
            request.setAttribute(ATTR_CODE_ERROR, e.getMessage());
        } catch (DataAccessException e) {
            log.error("Reader code change failed for {}", user.getPersonId(), e);
            request.setAttribute(ATTR_CODE_ERROR,
                    "Không đổi được mã độc giả, vui lòng thử lại");
        }
    }

    /**
     * Changes the password of the signed-in account after checking the current
     * one. A mismatch between the two new fields is rejected before the service
     * call so the reader does not lose their input.
     *
     * @param request current request
     * @param user    signed-in user
     * @return true when the password was changed and the session revoked
     */
    private boolean changePassword(HttpServletRequest request, SessionUser user) {
        String next = request.getParameter(PARAM_NEW_PASSWORD);
        String confirm = request.getParameter(PARAM_CONFIRM_PASSWORD);
        if (next != null && !next.equals(confirm)) {
            request.setAttribute(ATTR_PASSWORD_ERROR, "Mật khẩu xác nhận không khớp");
            return false;
        }
        try {
            passwordService().change(user.getPersonId(),
                    request.getParameter(PARAM_CURRENT_PASSWORD), next);
            SessionRegistry.invalidateUser(user.getPersonId());
            return true;
        } catch (LibraryException e) {
            request.setAttribute(ATTR_PASSWORD_ERROR, e.getMessage());
        } catch (DataAccessException e) {
            log.error("Password change failed for {}", user.getPersonId(), e);
            request.setAttribute(ATTR_PASSWORD_ERROR, "Không đổi được mật khẩu, vui lòng thử lại");
        }
        return false;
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
            request.setAttribute(ATTR_CODE,
                    readerCodeService().getOrCreate(user.getPersonId()));
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Reader profile failed for {}", user.getPersonId(), e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        } catch (LibraryException e) {
            log.error("Reader code failed for {}", user.getPersonId(), e);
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
