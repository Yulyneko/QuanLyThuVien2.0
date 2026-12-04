package quanlythuvien.web;

import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * Web path constants shared by filters and servlets.
 * <p>
 * Prefixes are matched against the request URI with the context path stripped,
 * so the rules stay independent from the deployment context.
 * </p>
 */
public final class WebPaths {

    public static final String LOGIN = "/login";
    public static final String LOGOUT = "/logout";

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
     * Request path relative to the web application context.
     *
     * @param request current request
     * @return path starting with {@code /}, or an empty string when unknown
     */
    public static String pathWithinContext(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri == null) {
            return "";
        }
        String context = request.getContextPath();
        if (context != null && !context.isEmpty() && uri.startsWith(context)) {
            return uri.substring(context.length());
        }
        return uri;
    }

    /**
     * True when the path belongs to a role-protected prefix.
     *
     * @param path context-relative path
     * @return true for protected paths
     */
    public static boolean isProtected(String path) {
        return PROTECTED_PREFIXES.stream().anyMatch(prefix -> matchesPrefix(path, prefix));
    }

    /**
     * True when the path points at a static asset.
     *
     * @param path context-relative path
     * @return true for static assets
     */
    public static boolean isPublicAsset(String path) {
        return PUBLIC_ASSET_PREFIXES.stream().anyMatch(prefix -> matchesPrefix(path, prefix));
    }

    /**
     * Matches an exact prefix or a path below it.
     *
     * @param path   context-relative path
     * @param prefix prefix without a trailing slash
     * @return true when the path equals the prefix or continues after {@code /}
     */
    public static boolean matchesPrefix(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }
}
