package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.web.WebPaths;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;

/**
 * Ends the current session and returns the visitor to the login page.
 * <p>
 * Only POST is accepted: a GET logout can be triggered by any third-party page
 * with an {@code <img>} tag, and the CSRF filter cannot protect a state change
 * that arrives as a safe method. The header form carries the session token, so
 * the request fails with 403 when the token is missing or stale.
 * </p>
 */
public class LogoutServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(LogoutServlet.class);

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        log.debug("Session closed");
        response.sendRedirect(request.getContextPath() + WebPaths.LOGIN);
    }
}
