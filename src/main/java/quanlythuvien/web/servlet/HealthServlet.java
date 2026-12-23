package quanlythuvien.web.servlet;

import quanlythuvien.util.DatabaseConnection;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Readiness probe for the container health check.
 * <p>
 * Answers {@code 200 OK} when the database pool is reachable and
 * {@code 503 DOWN} otherwise. The path is outside the role-protected
 * prefixes, so it needs no login.
 * </p>
 */
public class HealthServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.setContentType("text/plain;charset=UTF-8");
        boolean healthy;
        try {
            healthy = isHealthy();
        } catch (RuntimeException e) {
            healthy = false;
        }
        if (healthy) {
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write("OK");
        } else {
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.getWriter().write("DOWN");
        }
    }

    /**
     * Checks whether the pooled database is reachable; tests override this.
     *
     * @return true when the pool answers
     */
    protected boolean isHealthy() {
        return DatabaseConnection.getInstance().isHealthy();
    }
}
