package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.JdbcDocumentDao;
import quanlythuvien.service.CatalogService;
import quanlythuvien.util.DatabaseConnection;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Catalog dashboard for librarians, admins and readers.
 * <p>
 * Controller ruling R2: only catalog counters are shown here. Loan and fine
 * counters are wired in Task 13; this servlet never fabricates them.
 * </p>
 */
public class DashboardServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(DashboardServlet.class);

    private static final String VIEW = "/WEB-INF/views/dashboard.jsp";
    private static final String ATTR_STATS = "stats";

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

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            request.setAttribute(ATTR_STATS, catalogService().stats());
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Dashboard catalog counters failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }
}
