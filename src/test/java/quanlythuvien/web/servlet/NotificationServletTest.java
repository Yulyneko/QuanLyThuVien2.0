package quanlythuvien.web.servlet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.NotificationDao;
import quanlythuvien.model.NotificationItem;
import quanlythuvien.model.Role;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.NotificationService;
import quanlythuvien.web.SessionKeys;
import quanlythuvien.web.filter.NotificationBadgeFilter;

import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("NotificationServlet - signed-in user's inbox")
class NotificationServletTest {

    private NotificationDao notificationDao;
    private NotificationService service;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private RequestDispatcher dispatcher;
    private HttpSession session;

    @BeforeEach
    void setUp() {
        notificationDao = mock(NotificationDao.class);
        service = new NotificationService(notificationDao);
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        dispatcher = mock(RequestDispatcher.class);
        session = mock(HttpSession.class);
        when(request.getRequestDispatcher(NotificationServlet.VIEW)).thenReturn(dispatcher);
    }

    @Test
    @DisplayName("GET without session user answers 403 and never forwards")
    void get_WithoutSessionUser_SendsForbidden() throws Exception {
        when(request.getSession(false)).thenReturn(null);

        new StubNotificationServlet(service).doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
        verify(request, never()).getRequestDispatcher(NotificationServlet.VIEW);
        verifyNoInteractions(notificationDao);
    }

    @Test
    @DisplayName("GET loads the inbox and forwards without changing any data")
    void get_WithSessionUser_ForwardsInboxWithoutMarkingRead() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser("P002", "Nguyễn Văn B", Role.READER));
        List<NotificationItem> inbox = List.of(new NotificationItem(9L, "RESERVATION_READY",
                "Đặt trước sẵn sàng", "Giữ 72 giờ", false,
                LocalDateTime.of(2026, 12, 20, 9, 0)));
        when(notificationDao.byRecipient("P002", NotificationService.INBOX_LIMIT))
                .thenReturn(inbox);

        new StubNotificationServlet(service).doGet(request, response);

        verify(notificationDao).byRecipient("P002", NotificationService.INBOX_LIMIT);
        verify(request).setAttribute(NotificationServlet.ATTR_NOTIFICATIONS, inbox);
        verify(notificationDao, never()).markAllRead(anyString());
        verify(session, never()).removeAttribute(NotificationBadgeFilter.ATTR_CACHE_TIME);
        verify(dispatcher).forward(request, response);
        verify(response, never()).sendError(anyInt());
        assertThat(NotificationServlet.PATH).isEqualTo("/notifications");
    }

    @Test
    @DisplayName("POST without session user answers 403 and marks nothing read")
    void post_WithoutSessionUser_SendsForbidden() throws Exception {
        when(request.getSession(false)).thenReturn(null);

        new StubNotificationServlet(service).doPost(request, response);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
        verifyNoInteractions(notificationDao);
    }

    @Test
    @DisplayName("POST marks every notification read, clears the badge and redirects to GET")
    void post_WithSessionUser_MarksReadAndRedirects() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(request.getContextPath()).thenReturn("/quanlythuvien");
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser("P002", "Nguyễn Văn B", Role.READER));
        when(notificationDao.markAllRead("P002")).thenReturn(2);

        new StubNotificationServlet(service).doPost(request, response);

        verify(notificationDao).markAllRead("P002");
        verify(session).removeAttribute(NotificationBadgeFilter.ATTR_CACHE_TIME);
        verify(session).removeAttribute(NotificationBadgeFilter.ATTR_CACHE_COUNT);
        verify(response).sendRedirect("/quanlythuvien/notifications");
        verify(dispatcher, never()).forward(request, response);
    }

    private static final class StubNotificationServlet extends NotificationServlet {
        private static final long serialVersionUID = 1L;
        private final transient NotificationService service;

        StubNotificationServlet(NotificationService service) {
            this.service = service;
        }

        @Override
        protected NotificationService notificationService() {
            return service;
        }
    }
}
