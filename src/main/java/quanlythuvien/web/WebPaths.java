package quanlythuvien.web;

import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * Web path constants shared by filters and servlets.
 * <p>
 * Paths are derived from the container-normalized servlet path (plus path
 * info), so path parameters ({@code ;jsessionid=...}) and percent-encoded
 * characters have already been resolved by the container.
 * </p>
 */
public final class WebPaths {

    public static final String LOGIN = "/login";
    public static final String LOGOUT = "/logout";

    /** Public catalog search; deliberately outside the role-protected prefixes. */
    public static final String CATALOG = "/catalog";

    /** Public document detail page. */
    public static final String CATALOG_DETAIL = "/catalog/detail";

    /** Suffix appended to each role prefix for the dashboard page. */
    public static final String DASHBOARD = "/dashboard";

    public static final String ADMIN_PREFIX = "/admin";
    public static final String LIBRARIAN_PREFIX = "/librarian";
    public static final String READER_PREFIX = "/reader";

    public static final String LOGIN_VIEW = "/WEB-INF/views/login.jsp";
    public static final String FORBIDDEN_VIEW = "/WEB-INF/views/error/403.jsp";

    private static final List<String> PROTECTED_PREFIXES =
            List.of(ADMIN_PREFIX, LIBRARIAN_PREFIX, READER_PREFIX);
    private static final List<String> PUBLIC_ASSET_PREFIXES =
            List.of("/css", "/js", "/images");

    private WebPaths() {
    }

    /**
     * Container-resolved request path: servlet path plus path info when present.
     *
     * @param request current request
     * @return normalized path starting with {@code /}, or {@code null} when the
     *         container did not expose a servlet path
     */
    public static String resolvedPath(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        if (servletPath == null || servletPath.isEmpty()) {
            return null;
        }
        String pathInfo = request.getPathInfo();
        return pathInfo == null ? servletPath : servletPath + pathInfo;
    }

    /**
     * True when the path belongs to a role-protected prefix. An unresolved path
     * is treated as protected so callers fail closed.
     *
     * @param path context-relative path, possibly {@code null}
     * @return true for protected or unresolved paths
     */
    public static boolean isProtected(String path) {
        if (path == null) {
            return true;
        }
        return PROTECTED_PREFIXES.stream().anyMatch(prefix -> matchesPrefix(path, prefix));
    }

    /**
     * True when the path points at a static asset.
     *
     * @param path context-relative path, possibly {@code null}
     * @return true for static assets
     */
    public static boolean isPublicAsset(String path) {
        return path != null && PUBLIC_ASSET_PREFIXES.stream().anyMatch(prefix -> matchesPrefix(path, prefix));
    }

    /**
     * Matches an exact prefix or a path below it.
     *
     * @param path   context-relative path
     * @param prefix prefix without a trailing slash
     * @return true when the path equals the prefix or continues after {@code /}
     */
    public static boolean matchesPrefix(String path, String prefix) {
        return path != null && (path.equals(prefix) || path.startsWith(prefix + "/"));
    }
}
