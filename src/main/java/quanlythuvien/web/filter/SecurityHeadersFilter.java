package quanlythuvien.web.filter;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Adds baseline browser hardening headers to every response before the
 * request reaches authentication, role checks or a servlet.
 */
public class SecurityHeadersFilter implements Filter {

    /** Blocks framing of the application by other origins. */
    static final String X_FRAME_OPTIONS = "X-Frame-Options";

    /** Stops browsers from sniffing a different content type. */
    static final String X_CONTENT_TYPE_OPTIONS = "X-Content-Type-Options";

    /** Limits the referrer sent to other sites. */
    static final String REFERRER_POLICY = "Referrer-Policy";

    /** Restricts which resources the page may load. */
    static final String CONTENT_SECURITY_POLICY = "Content-Security-Policy";

    /** Disables browser features the application does not use. */
    static final String PERMISSIONS_POLICY = "Permissions-Policy";

    /** Prevents caching of authenticated pages in shared caches. */
    static final String CACHE_CONTROL = "Cache-Control";

    /** Forces HTTPS for one year once the request arrived over HTTPS. */
    static final String STRICT_TRANSPORT_SECURITY = "Strict-Transport-Security";

    private static final String FRAME_VALUE = "DENY";
    private static final String NOSNIFF_VALUE = "nosniff";
    private static final String REFERRER_VALUE = "strict-origin-when-cross-origin";
    private static final String CSP_VALUE = "default-src 'self'; script-src 'self'; "
            + "style-src 'self'; "
            + "font-src 'self'; img-src 'self' data:; "
            + "frame-ancestors 'none'; base-uri 'self'; form-action 'self'";
    private static final String PERMISSIONS_VALUE =
            "geolocation=(), microphone=(), camera=(), payment=()";
    private static final String HSTS_VALUE = "max-age=31536000; includeSubDomains";
    private static final String CACHE_VALUE = "no-store";
    private static final String ASSET_PREFIX = "/assets/";

    @Override
    public void init(FilterConfig filterConfig) {
        // No initialization required.
    }

    @Override
    public void destroy() {
        // No resources to release.
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (response instanceof HttpServletResponse) {
            HttpServletResponse http = (HttpServletResponse) response;
            applyHeaders(http);
            if (request instanceof HttpServletRequest) {
                applyRequestHeaders(http, (HttpServletRequest) request);
            }
        }
        chain.doFilter(request, response);
    }

    private static void applyHeaders(HttpServletResponse http) {
        http.setHeader(X_FRAME_OPTIONS, FRAME_VALUE);
        http.setHeader(X_CONTENT_TYPE_OPTIONS, NOSNIFF_VALUE);
        http.setHeader(REFERRER_POLICY, REFERRER_VALUE);
        http.setHeader(CONTENT_SECURITY_POLICY, CSP_VALUE);
        http.setHeader(PERMISSIONS_POLICY, PERMISSIONS_VALUE);
    }

    private static void applyRequestHeaders(HttpServletResponse http,
                                            HttpServletRequest incoming) {
        if (incoming.isSecure()) {
            http.setHeader(STRICT_TRANSPORT_SECURITY, HSTS_VALUE);
        }
        if (!isPublicAsset(incoming.getRequestURI())) {
            http.setHeader(CACHE_CONTROL, CACHE_VALUE);
        }
    }

    private static boolean isPublicAsset(String uri) {
        return uri != null && uri.contains(ASSET_PREFIX);
    }
}
