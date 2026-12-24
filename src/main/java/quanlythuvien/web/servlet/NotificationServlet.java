package quanlythuvien.web.servlet;

import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.dao.JdbcNotificationDao;
import quanlythuvien.model.NotificationItem;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.NotificationService;
import quanlythuvien.util.DatabaseConnection;
import quanlythuvien.web.SessionKeys;
import quanlythuvien.web.filter.NotificationBadgeFilter;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;

/**
 * Signed-in user's notification inbox at {@code /notifications}, filtered by
 * {@code target_person_id} from the session so a user only sees their own
 * notifications.
 */
public class NotificationServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    static final String PATH = "/notifications";
    static final String VIEW = "/WEB-INF/views/notification/list.jsp";
    static final String ATTR_NOTIFICATIONS = "notifications";

    /**
     * Notification service for this request; tests override it.
     *
     * @return notification service backed by the pooled database
     */
    protected NotificationService notificationService() {
        ConnectionProvider provider = () -> DatabaseConnection.getInstance().getConnection();
        return new NotificationService(new JdbcNotificationDao(provider));
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        List<NotificationItem> inbox = notificationService().inbox(user.personId());
        request.setAttribute(ATTR_NOTIFICATIONS, inbox);
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        notificationService().markAllRead(user.personId());
        NotificationBadgeFilter.invalidateCache(request.getSession(false));
        response.sendRedirect(request.getContextPath() + PATH);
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
