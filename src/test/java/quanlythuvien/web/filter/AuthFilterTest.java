package quanlythuvien.web.filter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import quanlythuvien.model.Role;
import quanlythuvien.model.SessionUser;
import quanlythuvien.web.SessionKeys;

import javax.servlet.FilterChain;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthFilter - authentication gate")
class AuthFilterTest {

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private HttpSession session;

    @Mock
    private FilterChain chain;

    private final AuthFilter filter = new AuthFilter();

    private void givenPath(String servletPath, String pathInfo) {
        given(request.getServletPath()).willReturn(servletPath);
        if (pathInfo != null) {
            given(request.getPathInfo()).willReturn(pathInfo);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/login",
            "/logout",
            "/assets/css/theme.css",
            "/assets/js/app.js",
            "/assets/images/logo.png"
    })
    @DisplayName("Public paths pass without a session")
    void publicPath_WithoutSession_Passes(String path) throws Exception {
        givenPath(path, null);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).sendRedirect(anyString());
    }

    @Test
    @DisplayName("Unauthenticated admin request redirects to context login")
    void protectedPath_WithoutSession_RedirectsToLogin() throws Exception {
        givenPath("/admin", "/dashboard");
        given(request.getContextPath()).willReturn("/app");
        given(request.getSession(false)).willReturn(null);

        filter.doFilter(request, response, chain);

        verify(response).sendRedirect("/app/login");
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    @DisplayName("Exact /admin without trailing slash is protected")
    void exactAdminPath_WithoutSession_RedirectsToLogin() throws Exception {
        givenPath("/admin", null);
        given(request.getContextPath()).willReturn("");
        given(request.getSession(false)).willReturn(null);

        filter.doFilter(request, response, chain);

        verify(response).sendRedirect("/login");
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    @DisplayName("jsessionid path parameter cannot bypass the admin gate")
    void adminPathWithJsessionId_WithoutSession_RedirectsToLogin() throws Exception {
        // Container strips ;jsessionid=abc: servletPath=/admin, pathInfo=/users.
        givenPath("/admin", "/users");
        given(request.getContextPath()).willReturn("");
        given(request.getSession(false)).willReturn(null);

        filter.doFilter(request, response, chain);

        verify(response).sendRedirect("/login");
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    @DisplayName("Percent-encoded admin path cannot bypass the admin gate")
    void percentEncodedAdminPath_WithoutSession_RedirectsToLogin() throws Exception {
        // Container decodes /%61dmin/users: servletPath=/admin, pathInfo=/users.
        givenPath("/admin", "/users");
        given(request.getContextPath()).willReturn("");
        given(request.getSession(false)).willReturn(null);

        filter.doFilter(request, response, chain);

        verify(response).sendRedirect("/login");
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    @DisplayName("Unauthenticated librarian request redirects to login")
    void librarianPath_WithoutSession_RedirectsToLogin() throws Exception {
        givenPath("/librarian", "/loans");
        given(request.getContextPath()).willReturn("");
        given(request.getSession(false)).willReturn(session);
        given(session.getAttribute(SessionKeys.USER)).willReturn(null);

        filter.doFilter(request, response, chain);

        verify(response).sendRedirect("/login");
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    @DisplayName("Authenticated reader reaches a protected path")
    void protectedPath_WithSession_Passes() throws Exception {
        givenPath("/reader", "/loans");
        given(request.getSession(false)).willReturn(session);
        given(session.getAttribute(SessionKeys.USER))
                .willReturn(new SessionUser("p1", "Doc Gia", Role.READER));

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).sendRedirect(anyString());
    }

    @Test
    @DisplayName("Non-protected application paths pass through")
    void unprotectedPath_Passes() throws Exception {
        givenPath("/catalog", null);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(request, never()).getSession(false);
    }
}
