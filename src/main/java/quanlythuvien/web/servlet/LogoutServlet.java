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
 * GET is kept for demo ergonomics; it only invalidates and redirects. Accepted
 * low-risk tradeoff: a GET logout is CSRF-able, but it performs no state change
 * beyond ending the user's own session.
 * </p>
 */
public class LogoutServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(LogoutServlet.class);

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        logout(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        logout(request, response);
    }

    private void logout(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        log.debug("Session closed");
        response.sendRedirect(request.getContextPath() + WebPaths.LOGIN);
    }
}
