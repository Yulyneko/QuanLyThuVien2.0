package quanlythuvien.web.filter;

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
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;

/**
 * Session-bound CSRF protection.
 * <p>
 * Safe pages receive a token in the session and as the {@code csrfToken}
 * request attribute. Mutating methods must echo the same token in the request
 * body, otherwise the request is answered with 403. Static assets, mutating
 * requests without a session and safe requests other than the login form do
 * not allocate a session.
 * </p>
 */
public class CsrfFilter implements Filter {

    /** Form parameter carrying the submitted token. */
    public static final String TOKEN_PARAM = SessionKeys.CSRF_TOKEN;

    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");
    private static final int TOKEN_BYTES = 32;
    private static final String QUERY_PAIR_DELIMITER = "[&;]";
    private static final SecureRandom RANDOM = new SecureRandom();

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
        if (WebPaths.isPublicAsset(path)) {
            chain.doFilter(request, response);
            return;
        }

        if (isMutating(request.getMethod())) {
            if (!hasValidToken(request)) {
                forbid(request, response);
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        // Only the login form needs a fresh session for guests; every other
        // safe request reuses an existing session so crawlers cannot fill the heap.
        boolean loginForm = "GET".equalsIgnoreCase(request.getMethod())
                && WebPaths.LOGIN.equals(path);
        HttpSession session = loginForm ? request.getSession(true) : request.getSession(false);
        if (session == null) {
            chain.doFilter(request, response);
            return;
        }
        String token = tokenFor(session);
        request.setAttribute(SessionKeys.CSRF_TOKEN, token);
        chain.doFilter(request, response);
    }

    private static boolean hasValidToken(HttpServletRequest request) {
        if (queryCarriesToken(request.getQueryString())) {
            return false;
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            return false;
        }
        Object stored = session.getAttribute(SessionKeys.CSRF_TOKEN);
        if (!(stored instanceof String)) {
            return false;
        }
        return tokensEqual(request.getParameter(TOKEN_PARAM), (String) stored);
    }

    private static void forbid(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        request.getRequestDispatcher(WebPaths.FORBIDDEN_VIEW).forward(request, response);
    }

    private static boolean isMutating(String method) {
        return method == null || !SAFE_METHODS.contains(method.toUpperCase(Locale.ROOT));
    }

    private static String tokenFor(HttpSession session) {
        Object existing = session.getAttribute(SessionKeys.CSRF_TOKEN);
        if (existing instanceof String) {
            return (String) existing;
        }
        String token = newToken();
        session.setAttribute(SessionKeys.CSRF_TOKEN, token);
        return token;
    }

    private static String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    /**
     * True when the raw query string carries the token parameter. The CSRF token
     * is accepted from the request body only.
     *
     * @param queryString raw query string, possibly {@code null}
     * @return true when a token parameter name is present
     */
    static boolean queryCarriesToken(String queryString) {
        if (queryString == null || queryString.isEmpty()) {
            return false;
        }
        for (String pair : queryString.split(QUERY_PAIR_DELIMITER)) {
            int equals = pair.indexOf('=');
            String name = equals < 0 ? pair : pair.substring(0, equals);
            try {
                if (TOKEN_PARAM.equals(URLDecoder.decode(name, StandardCharsets.UTF_8))) {
                    return true;
                }
            } catch (IllegalArgumentException e) {
                return true;
            }
        }
        return false;
    }

    /**
     * Constant-time, null-safe token comparison.
     *
     * @param submitted value sent by the client
     * @param expected  value stored in the session
     * @return true only when both are non-null and byte-identical
     */
    static boolean tokensEqual(String submitted, String expected) {
        if (submitted == null || expected == null) {
            return false;
        }
        return MessageDigest.isEqual(
                submitted.getBytes(StandardCharsets.UTF_8),
                expected.getBytes(StandardCharsets.UTF_8));
    }
}
