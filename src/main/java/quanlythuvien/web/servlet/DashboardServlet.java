package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.JdbcDashboardDao;
import quanlythuvien.dao.JdbcDocumentDao;
import quanlythuvien.model.Role;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.CatalogService;
import quanlythuvien.service.DashboardService;
import quanlythuvien.util.DatabaseConnection;
import quanlythuvien.web.SessionKeys;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;

/**
 * Dashboard for librarians, admins and readers.
 * <p>
 * Every role sees the catalog counters (documents, copies, categories); only
 * librarians and admins also see the work queue (loans out, returns to
 * inspect, unpaid fines, pending reservations). When a counter cannot be read
 * the request ends with the 500 error page instead of a half-filled page.
 * </p>
 */
public class DashboardServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(DashboardServlet.class);

    private static final String VIEW = "/WEB-INF/views/dashboard.jsp";
    private static final String ATTR_STATS = "stats";
    private static final String ATTR_QUEUE = "workQueue";

    /**
     * Catalog service for this request. Constructed per request so the servlet
     * holds no non-serializable state; unit tests override it with a fake DAO.
     *
     * @return catalog service backed by the pooled database
     */
    protected CatalogService catalogService() {
        return new CatalogService(new JdbcDocumentDao(
                () -> DatabaseConnection.getInstance().getConnection()));
    }

    /**
     * Work-queue service for this request.
     *
     * @return dashboard service backed by the pooled database
     */
    protected DashboardService dashboardService() {
        return new DashboardService(new JdbcDashboardDao(
                () -> DatabaseConnection.getInstance().getConnection()));
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            request.setAttribute(ATTR_STATS, catalogService().stats());
            if (canSeeWorkQueue(request)) {
                request.setAttribute(ATTR_QUEUE, dashboardService().workQueue());
            }
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Dashboard counters failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private static boolean canSeeWorkQueue(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return false;
        }
        Object value = session.getAttribute(SessionKeys.USER);
        if (!(value instanceof SessionUser user)) {
            return false;
        }
        return user.role() == Role.LIBRARIAN || user.role() == Role.ADMIN;
    }
}
