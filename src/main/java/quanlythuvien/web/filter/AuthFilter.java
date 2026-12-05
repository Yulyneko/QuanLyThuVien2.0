package quanlythuvien.web.filter;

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

/**
 * Rejects unauthenticated access to role-protected prefixes.
 * <p>
 * Public pages ({@code /login}, {@code /logout}) and static assets are always
 * allowed through; everything outside a protected prefix is left to the
 * downstream servlet. An unresolved path is treated as protected (fail closed).
 * </p>
 */
public class AuthFilter implements Filter {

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
        if (WebPaths.isPublicAsset(path) || !WebPaths.isProtected(path)) {
            chain.doFilter(request, response);
            return;
        }

        if (currentUser(request) == null) {
            response.sendRedirect(request.getContextPath() + WebPaths.LOGIN);
            return;
        }

        chain.doFilter(request, response);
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
