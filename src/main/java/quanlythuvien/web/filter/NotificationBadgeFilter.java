package quanlythuvien.web.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.JdbcNotificationDao;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.NotificationService;
import quanlythuvien.util.DatabaseConnection;
import quanlythuvien.web.SessionKeys;
import quanlythuvien.web.WebPaths;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Objects;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Exposes the signed-in user's unread notification count to every page so the
 * sidebar can render a badge.
 * <p>
 * The count is cached in the session for a short time to avoid querying the
 * database on every request. If the database read fails, the page still loads
 * with zero unread notifications, the failure is logged, and the cache is
 * cleared so the next request retries instead of reusing a stale value.
 * </p>
 */
public class NotificationBadgeFilter implements Filter {

    /** Request attribute holding the unread count. */
    public static final String ATTR_UNREAD = "notificationUnreadCount";

    /** Session attribute holding the cached unread count. */
    public static final String ATTR_CACHE_COUNT = "notificationUnreadCachedCount";

    /** Session attribute holding the time the cached count was read. */
    public static final String ATTR_CACHE_TIME = "notificationUnreadCachedAt";

    /** How long a cached unread count stays valid. */
    static final long CACHE_TTL_MILLIS = 30_000L;

    private static final Logger log = LoggerFactory.getLogger(NotificationBadgeFilter.class);

    private final Supplier<NotificationService> serviceSupplier;
    private final LongSupplier clock;

    /**
     * Creates the filter backed by the pooled database.
     */
    public NotificationBadgeFilter() {
        this(() -> new NotificationService(new JdbcNotificationDao(
                () -> DatabaseConnection.getInstance().getConnection())));
    }

    NotificationBadgeFilter(Supplier<NotificationService> serviceSupplier) {
        this(serviceSupplier, System::currentTimeMillis);
    }

    NotificationBadgeFilter(Supplier<NotificationService> serviceSupplier, LongSupplier clock) {
        this.serviceSupplier = Objects.requireNonNull(serviceSupplier, "serviceSupplier");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Drops the cached unread count so the next request queries the database.
     *
     * @param session signed-in user's session, may be {@code null}
     */
    public static void invalidateCache(HttpSession session) {
        if (session != null) {
            session.removeAttribute(ATTR_CACHE_TIME);
            session.removeAttribute(ATTR_CACHE_COUNT);
        }
    }

    @Override
    public void init(FilterConfig filterConfig) {
        // No initialization required.
    }

    @Override
    public void destroy() {
        // No resources to release.
    }

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse,
                         FilterChain chain) throws IOException, ServletException {
        if (!(servletRequest instanceof HttpServletRequest)
                || !(servletResponse instanceof HttpServletResponse)) {
            chain.doFilter(servletRequest, servletResponse);
            return;
        }
        HttpServletRequest request = (HttpServletRequest) servletRequest;
        HttpServletResponse response = (HttpServletResponse) servletResponse;
        if (WebPaths.isPublicAsset(WebPaths.resolvedPath(request))) {
            chain.doFilter(request, response);
            return;
        }
        HttpSession session = request.getSession(false);
        SessionUser user = currentUser(session);
        if (user == null) {
            chain.doFilter(request, response);
            return;
        }
        int unread = resolveUnread(session, user);
        request.setAttribute(ATTR_UNREAD, unread);
        chain.doFilter(request, response);
    }

    private int resolveUnread(HttpSession session, SessionUser user) {
        long now = clock.getAsLong();
        Object cachedAt = session.getAttribute(ATTR_CACHE_TIME);
        Object cachedCount = session.getAttribute(ATTR_CACHE_COUNT);
        if (cachedAt instanceof Long && cachedCount instanceof Integer) {
            long age = now - (Long) cachedAt;
            if (age >= 0 && age < CACHE_TTL_MILLIS) {
                return (Integer) cachedCount;
            }
        }
        try {
            int unread = serviceSupplier.get().unreadCount(user.personId());
            session.setAttribute(ATTR_CACHE_TIME, now);
            session.setAttribute(ATTR_CACHE_COUNT, unread);
            return unread;
        } catch (DataAccessException e) {
            log.warn("Không đếm được thông báo chưa đọc của {}", user.personId(), e);
            invalidateCache(session);
            return 0;
        }
    }

    private static SessionUser currentUser(HttpSession session) {
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(SessionKeys.USER);
        return value instanceof SessionUser ? (SessionUser) value : null;
    }
}
