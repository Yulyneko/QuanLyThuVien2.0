package quanlythuvien.web.filter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import quanlythuvien.web.SessionKeys;
import quanlythuvien.web.WebPaths;

import javax.servlet.FilterChain;
import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@DisplayName("CsrfFilter - token generation and validation")
class CsrfFilterTest {

    private static final String TOKEN = "0123456789abcdef0123456789abcdef";

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private HttpSession session;

    @Mock
    private RequestDispatcher dispatcher;

    @Mock
    private FilterChain chain;

    private final CsrfFilter filter = new CsrfFilter();

    @Test
    @DisplayName("GET creates and exposes a session token")
    void get_WithoutToken_GeneratesToken() throws Exception {
        given(request.getMethod()).willReturn("GET");
        given(request.getServletPath()).willReturn("/login");
        given(request.getSession(true)).willReturn(session);
        given(session.getAttribute(SessionKeys.CSRF_TOKEN)).willReturn(null);

        filter.doFilter(request, response, chain);

        ArgumentCaptor<String> tokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(session).setAttribute(eq(SessionKeys.CSRF_TOKEN), tokenCaptor.capture());
        String token = tokenCaptor.getValue();
        assertThat(token).isNotBlank().hasSizeGreaterThanOrEqualTo(32);
        verify(request).setAttribute(SessionKeys.CSRF_TOKEN, token);
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("GET reuses the token already stored in session")
    void get_WithExistingToken_ReusesToken() throws Exception {
        given(request.getMethod()).willReturn("GET");
        given(request.getServletPath()).willReturn("/login");
        given(request.getSession(true)).willReturn(session);
        given(session.getAttribute(SessionKeys.CSRF_TOKEN)).willReturn(TOKEN);

        filter.doFilter(request, response, chain);

        verify(session, never()).setAttribute(eq(SessionKeys.CSRF_TOKEN), anyString());
        verify(request).setAttribute(SessionKeys.CSRF_TOKEN, TOKEN);
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("HEAD passes and receives a token")
    void head_WithoutToken_Passes() throws Exception {
        given(request.getMethod()).willReturn("HEAD");
        given(request.getServletPath()).willReturn("/login");
        given(request.getSession(false)).willReturn(session);
        given(session.getAttribute(SessionKeys.CSRF_TOKEN)).willReturn(TOKEN);

        filter.doFilter(request, response, chain);

        verify(request).setAttribute(SessionKeys.CSRF_TOKEN, TOKEN);
        verify(chain).doFilter(request, response);
        verify(request, never()).getSession(true);
    }

    @Test
    @DisplayName("POST with the matching body token passes")
    void post_WithMatchingToken_Passes() throws Exception {
        given(request.getMethod()).willReturn("POST");
        given(request.getSession(false)).willReturn(session);
        given(session.getAttribute(SessionKeys.CSRF_TOKEN)).willReturn(TOKEN);
        given(request.getParameter(CsrfFilter.TOKEN_PARAM)).willReturn(TOKEN);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).setStatus(HttpServletResponse.SC_FORBIDDEN);
    }

    @Test
    @DisplayName("POST without a token is rejected with 403 without creating a session")
    void post_WithoutToken_Forbidden() throws Exception {
        given(request.getMethod()).willReturn("POST");
        given(request.getSession(false)).willReturn(null);
        given(request.getRequestDispatcher(WebPaths.FORBIDDEN_VIEW)).willReturn(dispatcher);

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(dispatcher).forward(request, response);
        verify(chain, never()).doFilter(request, response);
        verify(request, never()).getSession(true);
    }

    @Test
    @DisplayName("POST with a wrong token is rejected with 403")
    void post_WithWrongToken_Forbidden() throws Exception {
        given(request.getMethod()).willReturn("POST");
        given(request.getSession(false)).willReturn(session);
        given(session.getAttribute(SessionKeys.CSRF_TOKEN)).willReturn(TOKEN);
        given(request.getParameter(CsrfFilter.TOKEN_PARAM)).willReturn("wrong-token");
        given(request.getRequestDispatcher(WebPaths.FORBIDDEN_VIEW)).willReturn(dispatcher);

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(dispatcher).forward(request, response);
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    @DisplayName("POST with the token only in the query string is rejected")
    void post_WithTokenInQueryOnly_Forbidden() throws Exception {
        given(request.getMethod()).willReturn("POST");
        given(request.getQueryString()).willReturn("csrfToken=" + TOKEN);
        given(request.getRequestDispatcher(WebPaths.FORBIDDEN_VIEW)).willReturn(dispatcher);

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(dispatcher).forward(request, response);
        verify(chain, never()).doFilter(request, response);
        verify(request, never()).getSession(false);
    }

    @Test
    @DisplayName("DELETE also requires a body token")
    void delete_WithoutToken_Forbidden() throws Exception {
        given(request.getMethod()).willReturn("DELETE");
        given(request.getSession(false)).willReturn(session);
        given(session.getAttribute(SessionKeys.CSRF_TOKEN)).willReturn(TOKEN);
        given(request.getParameter(CsrfFilter.TOKEN_PARAM)).willReturn(null);
        given(request.getRequestDispatcher(WebPaths.FORBIDDEN_VIEW)).willReturn(dispatcher);

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(chain, never()).doFilter(request, response);
    }

    @ParameterizedTest
    @ValueSource(strings = {"HEAD", "OPTIONS"})
    @DisplayName("Safe read methods pass without a token")
    void safeReadMethods_Pass(String method) throws Exception {
        given(request.getMethod()).willReturn(method);
        given(request.getServletPath()).willReturn("/catalog");
        given(request.getSession(false)).willReturn(session);
        given(session.getAttribute(SessionKeys.CSRF_TOKEN)).willReturn(TOKEN);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(request, never()).getParameter(CsrfFilter.TOKEN_PARAM);
    }

    @Test
    @DisplayName("anonymous GET on a public page does not allocate a session")
    void get_PublicPageWithoutSession_DoesNotCreateSession() throws Exception {
        given(request.getMethod()).willReturn("GET");
        given(request.getServletPath()).willReturn("/catalog");
        given(request.getSession(false)).willReturn(null);

        filter.doFilter(request, response, chain);

        verify(request, never()).getSession(true);
        verify(request, never()).setAttribute(eq(SessionKeys.CSRF_TOKEN), anyString());
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("anonymous GET on the public detail page does not allocate a session")
    void get_PublicDetailWithoutSession_DoesNotCreateSession() throws Exception {
        given(request.getMethod()).willReturn("GET");
        given(request.getServletPath()).willReturn("/catalog/detail");
        given(request.getSession(false)).willReturn(null);

        filter.doFilter(request, response, chain);

        verify(request, never()).getSession(true);
        verify(request, never()).setAttribute(eq(SessionKeys.CSRF_TOKEN), anyString());
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("GET on a protected path without a session does not allocate one")
    void get_ProtectedPathWithoutSession_DoesNotCreateSession() throws Exception {
        given(request.getMethod()).willReturn("GET");
        given(request.getServletPath()).willReturn("/reader/loans");
        given(request.getSession(false)).willReturn(null);

        filter.doFilter(request, response, chain);

        verify(request, never()).getSession(true);
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("GET on a public page with an existing session creates its token once")
    void get_PublicPageWithSession_CreatesTokenInExistingSession() throws Exception {
        given(request.getMethod()).willReturn("GET");
        given(request.getServletPath()).willReturn("/catalog/detail");
        given(request.getSession(false)).willReturn(session);
        given(session.getAttribute(SessionKeys.CSRF_TOKEN)).willReturn(null);

        filter.doFilter(request, response, chain);

        ArgumentCaptor<String> tokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(session).setAttribute(eq(SessionKeys.CSRF_TOKEN), tokenCaptor.capture());
        verify(request).setAttribute(SessionKeys.CSRF_TOKEN, tokenCaptor.getValue());
        verify(request, never()).getSession(true);
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("GET on a public page with an existing session reuses its token")
    void get_PublicPageWithExistingToken_ReusesToken() throws Exception {
        given(request.getMethod()).willReturn("GET");
        given(request.getServletPath()).willReturn("/catalog");
        given(request.getSession(false)).willReturn(session);
        given(session.getAttribute(SessionKeys.CSRF_TOKEN)).willReturn(TOKEN);

        filter.doFilter(request, response, chain);

        verify(session, never()).setAttribute(eq(SessionKeys.CSRF_TOKEN), anyString());
        verify(request).setAttribute(SessionKeys.CSRF_TOKEN, TOKEN);
        verify(request, never()).getSession(true);
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("Static assets do not create a session or token")
    void staticAsset_DoesNotCreateSession() throws Exception {
        given(request.getServletPath()).willReturn("/assets/css/theme.css");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(request, never()).getSession(false);
        verify(request, never()).getSession(true);
        verify(request, never()).setAttribute(eq(SessionKeys.CSRF_TOKEN), anyString());
        verifyNoInteractions(session);
    }
}
