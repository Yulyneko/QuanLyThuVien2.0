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
import quanlythuvien.web.WebPaths;

import javax.servlet.FilterChain;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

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

    @ParameterizedTest
    @ValueSource(strings = {
            "/login",
            "/logout",
            "/css/app.css",
            "/js/app.js",
            "/images/logo.png"
    })
    @DisplayName("Public paths pass without a session")
    void publicPath_WithoutSession_Passes(String path) throws Exception {
        given(request.getRequestURI()).willReturn(path);
        given(request.getContextPath()).willReturn("");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).sendRedirect(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    @DisplayName("Unauthenticated admin request redirects to context login")
    void protectedPath_WithoutSession_RedirectsToLogin() throws Exception {
        given(request.getRequestURI()).willReturn("/app/admin/dashboard");
        given(request.getContextPath()).willReturn("/app");
        given(request.getSession(false)).willReturn(null);

        filter.doFilter(request, response, chain);

        verify(response).sendRedirect("/app/login");
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    @DisplayName("Unauthenticated librarian request redirects to login")
    void librarianPath_WithoutSession_RedirectsToLogin() throws Exception {
        given(request.getRequestURI()).willReturn("/librarian/loans");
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
        given(request.getRequestURI()).willReturn("/reader/loans");
        given(request.getContextPath()).willReturn("");
        given(request.getSession(false)).willReturn(session);
        given(session.getAttribute(SessionKeys.USER))
                .willReturn(new SessionUser("p1", "Doc Gia", Role.READER));

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).sendRedirect(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    @DisplayName("Non-protected application paths pass through")
    void unprotectedPath_Passes() throws Exception {
        given(request.getRequestURI()).willReturn("/catalog");
        given(request.getContextPath()).willReturn("");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(request, never()).getSession(false);
    }
}
