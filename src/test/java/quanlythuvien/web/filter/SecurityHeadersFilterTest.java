package quanlythuvien.web.filter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.servlet.FilterChain;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SecurityHeadersFilter - baseline response headers")
class SecurityHeadersFilterTest {

    @Mock
    private ServletRequest request;

    @Mock
    private ServletResponse response;

    @Mock
    private FilterChain chain;

    private final SecurityHeadersFilter filter = new SecurityHeadersFilter();

    @Test
    @DisplayName("sets hardening headers before continuing the chain")
    void doFilter_HttpResponse_SetsHeadersAndContinues() throws Exception {
        HttpServletResponse http = mock(HttpServletResponse.class);

        filter.doFilter(request, http, chain);

        verify(http).setHeader(SecurityHeadersFilter.X_FRAME_OPTIONS, "DENY");
        verify(http).setHeader(SecurityHeadersFilter.X_CONTENT_TYPE_OPTIONS, "nosniff");
        verify(http).setHeader(SecurityHeadersFilter.REFERRER_POLICY,
                "strict-origin-when-cross-origin");
        verify(http).setHeader(eq(SecurityHeadersFilter.CONTENT_SECURITY_POLICY), anyString());
        verify(http).setHeader(SecurityHeadersFilter.CONTENT_SECURITY_POLICY,
                "default-src 'self'; script-src 'self'; style-src 'self'; font-src 'self'; "
                        + "img-src 'self' data:; frame-ancestors 'none'; base-uri 'self'; "
                        + "form-action 'self'");
        verify(http).setHeader(eq(SecurityHeadersFilter.PERMISSIONS_POLICY), anyString());
        verify(chain).doFilter(request, http);
    }

    @Test
    @DisplayName("adds no-store and HSTS for secure page requests")
    void doFilter_SecurePage_SetsCacheAndHsts() throws Exception {
        HttpServletRequest incoming = mock(HttpServletRequest.class);
        HttpServletResponse http = mock(HttpServletResponse.class);
        when(incoming.isSecure()).thenReturn(true);
        when(incoming.getRequestURI()).thenReturn("/quanlythuvien/loans");

        filter.doFilter(incoming, http, chain);

        verify(http).setHeader(SecurityHeadersFilter.CACHE_CONTROL, "no-store");
        verify(http).setHeader(eq(SecurityHeadersFilter.STRICT_TRANSPORT_SECURITY), anyString());
    }

    @Test
    @DisplayName("does not send no-store or HSTS for public assets over HTTP")
    void doFilter_HttpAsset_SkipsCacheAndHsts() throws Exception {
        HttpServletRequest incoming = mock(HttpServletRequest.class);
        HttpServletResponse http = mock(HttpServletResponse.class);
        when(incoming.isSecure()).thenReturn(false);
        when(incoming.getRequestURI()).thenReturn("/quanlythuvien/assets/css/theme.css");

        filter.doFilter(incoming, http, chain);

        verify(http, never()).setHeader(eq(SecurityHeadersFilter.CACHE_CONTROL), anyString());
        verify(http, never()).setHeader(eq(SecurityHeadersFilter.STRICT_TRANSPORT_SECURITY), anyString());
    }

    @Test
    @DisplayName("leaves a non-HTTP response untouched and continues")
    void doFilter_NonHttpResponse_Continues() throws Exception {
        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }
}
