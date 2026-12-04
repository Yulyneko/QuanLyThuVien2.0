package quanlythuvien.web.filter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import quanlythuvien.model.Role;
import quanlythuvien.model.SessionUser;
import quanlythuvien.web.SessionKeys;
import quanlythuvien.web.WebPaths;

import javax.servlet.FilterChain;
import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("RoleFilter - URL prefix authorization")
class RoleFilterTest {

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

    private final RoleFilter filter = new RoleFilter();

    private void givenUser(Role role) {
        given(request.getSession(false)).willReturn(session);
        given(session.getAttribute(SessionKeys.USER))
                .willReturn(new SessionUser("p1", "Nguoi Dung", role));
    }

    @Test
    @DisplayName("Admin path rejects reader with 403 forward")
    void adminPath_WithReader_Forbidden() throws Exception {
        given(request.getRequestURI()).willReturn("/admin/users");
        given(request.getContextPath()).willReturn("");
        givenUser(Role.READER);
        given(request.getRequestDispatcher(WebPaths.FORBIDDEN_VIEW)).willReturn(dispatcher);

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(dispatcher).forward(request, response);
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    @DisplayName("Admin path allows admin")
    void adminPath_WithAdmin_Passes() throws Exception {
        given(request.getRequestURI()).willReturn("/admin/users");
        given(request.getContextPath()).willReturn("");
        givenUser(Role.ADMIN);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("Librarian path allows librarian")
    void librarianPath_WithLibrarian_Passes() throws Exception {
        given(request.getRequestURI()).willReturn("/librarian/loans");
        given(request.getContextPath()).willReturn("");
        givenUser(Role.LIBRARIAN);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("Librarian path also allows admin")
    void librarianPath_WithAdmin_Passes() throws Exception {
        given(request.getRequestURI()).willReturn("/librarian/loans");
        given(request.getContextPath()).willReturn("");
        givenUser(Role.ADMIN);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("Reader path allows reader")
    void readerPath_WithReader_Passes() throws Exception {
        given(request.getRequestURI()).willReturn("/reader/loans");
        given(request.getContextPath()).willReturn("");
        givenUser(Role.READER);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("Reader path rejects librarian")
    void readerPath_WithLibrarian_Forbidden() throws Exception {
        given(request.getRequestURI()).willReturn("/reader/loans");
        given(request.getContextPath()).willReturn("");
        givenUser(Role.LIBRARIAN);
        given(request.getRequestDispatcher(WebPaths.FORBIDDEN_VIEW)).willReturn(dispatcher);

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(dispatcher).forward(request, response);
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    @DisplayName("Missing session on a role prefix is forbidden")
    void rolePath_WithoutSession_Forbidden() throws Exception {
        given(request.getRequestURI()).willReturn("/admin/users");
        given(request.getContextPath()).willReturn("");
        given(request.getSession(false)).willReturn(null);
        given(request.getRequestDispatcher(WebPaths.FORBIDDEN_VIEW)).willReturn(dispatcher);

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(dispatcher).forward(request, response);
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    @DisplayName("Paths outside role prefixes pass through")
    void unprefixedPath_Passes() throws Exception {
        given(request.getRequestURI()).willReturn("/catalog");
        given(request.getContextPath()).willReturn("");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(request, never()).getSession(false);
    }

    @Test
    @DisplayName("Prefix match respects context path")
    void prefixedPath_WithContext_IsMatched() throws Exception {
        given(request.getRequestURI()).willReturn("/app/admin/users");
        given(request.getContextPath()).willReturn("/app");
        givenUser(Role.ADMIN);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }
}
