package quanlythuvien.web.filter;

import quanlythuvien.model.Role;
import quanlythuvien.model.SessionUser;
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
import java.util.Map;
import java.util.Set;

/**
 * Authorizes requests by URL prefix:
 * <ul>
 *   <li>{@code /admin/*} requires {@link Role#ADMIN};</li>
 *   <li>{@code /librarian/*} requires {@link Role#LIBRARIAN} or {@link Role#ADMIN};</li>
 *   <li>{@code /reader/*} requires {@link Role#READER}.</li>
 * </ul>
 * Paths outside these prefixes pass through untouched. An unresolved path is
 * denied (fail closed).
 */
public class RoleFilter implements Filter {

    private static final Set<Role> ADMIN_ONLY = Set.of(Role.ADMIN);
    private static final Set<Role> LIBRARIAN_OR_ADMIN = Set.of(Role.LIBRARIAN, Role.ADMIN);
    private static final Set<Role> READER_ONLY = Set.of(Role.READER);

    private static final Map<String, Set<Role>> ROLE_RULES = Map.of(
            WebPaths.ADMIN_PREFIX, ADMIN_ONLY,
            WebPaths.LIBRARIAN_PREFIX, LIBRARIAN_OR_ADMIN,
            WebPaths.READER_PREFIX, READER_ONLY);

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

        String path = WebPaths.resolvedPath(request);
        if (path == null) {
            forbidden(request, response);
            return;
        }

        Set<Role> allowed = allowedRoles(path);
        if (allowed.isEmpty()) {
            chain.doFilter(request, response);
            return;
        }

        SessionUser user = currentUser(request);
        if (user == null || !allowed.contains(user.role())) {
            forbidden(request, response);
            return;
        }

        chain.doFilter(request, response);
    }

    /**
     * Roles permitted for a context-relative path.
     *
     * @param path context-relative path
     * @return allowed roles, or an empty set when the path is not role-protected
     */
    public static Set<Role> allowedRoles(String path) {
        return ROLE_RULES.entrySet().stream()
                .filter(entry -> WebPaths.matchesPrefix(path, entry.getKey()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(Set.of());
    }

    private static void forbidden(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        request.getRequestDispatcher(WebPaths.FORBIDDEN_VIEW).forward(request, response);
    }

    private SessionUser currentUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(SessionKeys.USER);
        return value instanceof SessionUser ? (SessionUser) value : null;
    }
}
