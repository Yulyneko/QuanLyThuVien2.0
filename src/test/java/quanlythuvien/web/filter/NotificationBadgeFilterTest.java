package quanlythuvien.web.filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.NotificationDao;
import quanlythuvien.model.Role;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.NotificationService;
import quanlythuvien.web.SessionKeys;

import javax.servlet.FilterChain;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationBadgeFilter - unread count for the sidebar")
class NotificationBadgeFilterTest {

    @Mock
    private NotificationDao dao;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private HttpSession session;

    @Mock
    private FilterChain chain;

    private NotificationBadgeFilter filter;

    @BeforeEach
    void setUp() {
        filter = new NotificationBadgeFilter(() -> new NotificationService(dao));
    }

    @Test
    @DisplayName("authenticated request exposes the unread count and continues")
    void authenticated_ExposesUnreadCount() throws Exception {
        given(request.getServletPath()).willReturn("/reader");
        given(request.getPathInfo()).willReturn("/dashboard");
        given(request.getSession(false)).willReturn(session);
        given(session.getAttribute(SessionKeys.USER))
                .willReturn(new SessionUser("P002", "Nguyễn Văn B", Role.READER));
        given(dao.countUnread("P002")).willReturn(3);

        filter.doFilter(request, response, chain);

        verify(request).setAttribute(NotificationBadgeFilter.ATTR_UNREAD, 3);
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("anonymous request never queries notifications")
    void anonymous_SkipsBadge() throws Exception {
        given(request.getServletPath()).willReturn("/catalog");
        given(request.getSession(false)).willReturn(null);

        filter.doFilter(request, response, chain);

        verify(request, never()).setAttribute(NotificationBadgeFilter.ATTR_UNREAD, 0);
        verifyNoInteractions(dao);
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("static assets skip the badge query")
    void publicAsset_SkipsBadge() throws Exception {
        given(request.getServletPath()).willReturn("/assets/css/theme.css");

        filter.doFilter(request, response, chain);

        verify(request, never()).setAttribute(NotificationBadgeFilter.ATTR_UNREAD, 0);
        verifyNoInteractions(dao);
        verify(request, never()).getSession(false);
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("database failure falls back to zero so the page still loads")
    void databaseFailure_ExposesZero() throws Exception {
        given(request.getServletPath()).willReturn("/reader");
        given(request.getPathInfo()).willReturn(null);
        given(request.getSession(false)).willReturn(session);
        given(session.getAttribute(SessionKeys.USER))
                .willReturn(new SessionUser("P002", "Nguyễn Văn B", Role.READER));
        given(dao.countUnread("P002")).willThrow(new DataAccessException("boom", null));

        filter.doFilter(request, response, chain);

        verify(request).setAttribute(NotificationBadgeFilter.ATTR_UNREAD, 0);
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("cached unread count is reused within the TTL")
    void cachedCount_WithinTtl_QueriesOnce() throws Exception {
        AtomicLong now = new AtomicLong(1_000L);
        givenCachedSession();
        given(dao.countUnread("P002")).willReturn(3);
        NotificationBadgeFilter cachedFilter = filterWithClock(now);

        cachedFilter.doFilter(request, response, chain);
        now.set(1_000L + NotificationBadgeFilter.CACHE_TTL_MILLIS - 1);
        cachedFilter.doFilter(request, response, chain);

        verify(dao, times(1)).countUnread("P002");
        verify(request, times(2)).setAttribute(NotificationBadgeFilter.ATTR_UNREAD, 3);
        verify(chain, times(2)).doFilter(request, response);
    }

    @Test
    @DisplayName("expired unread count is queried again at the TTL boundary")
    void cachedCount_AfterTtl_QueriesAgain() throws Exception {
        AtomicLong now = new AtomicLong(1_000L);
        givenCachedSession();
        given(dao.countUnread("P002")).willReturn(3, 5);
        NotificationBadgeFilter cachedFilter = filterWithClock(now);

        cachedFilter.doFilter(request, response, chain);
        now.set(1_000L + NotificationBadgeFilter.CACHE_TTL_MILLIS);
        cachedFilter.doFilter(request, response, chain);

        verify(dao, times(2)).countUnread("P002");
        verify(request).setAttribute(NotificationBadgeFilter.ATTR_UNREAD, 3);
        verify(request).setAttribute(NotificationBadgeFilter.ATTR_UNREAD, 5);
    }

    private NotificationBadgeFilter filterWithClock(AtomicLong now) {
        return new NotificationBadgeFilter(() -> new NotificationService(dao), now::get);
    }

    private void givenCachedSession() throws Exception {
        Map<String, Object> attributes = new HashMap<>();
        SessionUser user = new SessionUser("P002", "Nguyễn Văn B", Role.READER);
        given(request.getServletPath()).willReturn("/reader");
        given(request.getPathInfo()).willReturn("/dashboard");
        given(request.getSession(false)).willReturn(session);
        given(session.getAttribute(anyString())).willAnswer(invocation -> {
            String name = invocation.getArgument(0);
            return SessionKeys.USER.equals(name) ? user : attributes.get(name);
        });
        doAnswer(invocation -> {
            attributes.put(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(session).setAttribute(anyString(), any());
    }
}
