package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.JdbcPersonDao;
import quanlythuvien.dao.JdbcReaderDao;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.ClockProvider;
import quanlythuvien.service.ReaderService;
import quanlythuvien.util.DatabaseConnection;
import quanlythuvien.web.SessionKeys;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;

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

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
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
