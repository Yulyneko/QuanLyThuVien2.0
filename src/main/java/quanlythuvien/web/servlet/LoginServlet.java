package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.model.Role;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.AuthService;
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
 * Renders the login form and authenticates credentials through {@link AuthService}.
 * <p>
 * Failures always show the same generic message so the form never reveals
 * whether a username exists.
 * </p>
 */
public class LoginServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(LoginServlet.class);

    private static final String PARAM_USERNAME = "username";
    private static final String PARAM_PASSWORD = "password";
    private static final String ATTR_ERROR = "error";
    private static final String ATTR_USERNAME = "username";

    private static final String GENERIC_LOGIN_ERROR = "Tên đăng nhập hoặc mật khẩu không đúng";

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.getRequestDispatcher(WebPaths.LOGIN_VIEW).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String username = request.getParameter(PARAM_USERNAME);
        String password = request.getParameter(PARAM_PASSWORD);

        AuthService.LoginResult result = authenticate(username, password);
        Role role = result == null ? null : parseRole(result.role());

        if (result == null || role == null) {
            showForm(request, response, username);
            return;
        }

        HttpSession previous = request.getSession(false);
        if (previous != null) {
            previous.invalidate();
        }
        HttpSession session = request.getSession(true);
        session.setAttribute(SessionKeys.USER,
                new SessionUser(result.id(), result.fullName(), role));
        SessionRegistry.register(result.id(), session);
        log.info("Login succeeded for person {}", result.id());

        response.sendRedirect(request.getContextPath() + homeFor(role));
    }

    /**
     * Authentication service for this request; tests may override it.
     *
     * @return service backed by the pooled database
     */
    protected AuthService authService() {
        return new AuthService(() -> DatabaseConnection.getInstance().getConnection());
    }

    private AuthService.LoginResult authenticate(String username, String password) {
        try {
            String normalized = username == null ? "" : username.trim();
            return authService().login(normalized, password);
        } catch (IllegalArgumentException ignored) {
            log.debug("Login rejected: invalid credentials input");
            return null;
        }
    }

    private static Role parseRole(String rawRole) {
        if (rawRole == null) {
            log.error("Login rejected: account has no role");
            return null;
        }
        try {
            return Role.valueOf(rawRole);
        } catch (IllegalArgumentException e) {
            log.error("Login rejected: unknown role {}", rawRole, e);
            return null;
        }
    }

    private static String homeFor(Role role) {
        return switch (role) {
            case ADMIN -> WebPaths.ADMIN_PREFIX + WebPaths.DASHBOARD;
            case LIBRARIAN -> WebPaths.LIBRARIAN_PREFIX + WebPaths.DASHBOARD;
            case READER -> WebPaths.READER_PREFIX + WebPaths.DASHBOARD;
        };
    }

    private static void showForm(HttpServletRequest request, HttpServletResponse response,
                                 String username) throws ServletException, IOException {
        request.setAttribute(ATTR_ERROR, GENERIC_LOGIN_ERROR);
        request.setAttribute(ATTR_USERNAME, username == null ? "" : username);
        request.getRequestDispatcher(WebPaths.LOGIN_VIEW).forward(request, response);
    }
}
