package quanlythuvien.web.servlet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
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
import static org.mockito.Mockito.inOrder;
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
    @DisplayName("GET marks every notification read, clears the badge, loads inbox and forwards")
    void get_WithSessionUser_ForwardsInbox() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionKeys.USER))
                .thenReturn(new SessionUser("P002", "Nguyễn Văn B", Role.READER));
        List<NotificationItem> inbox = List.of(new NotificationItem(9L, "RESERVATION_READY",
                "Đặt trước sẵn sàng", "Giữ 72 giờ", false,
                LocalDateTime.of(2026, 12, 20, 9, 0)));
        when(notificationDao.byRecipient("P002", NotificationService.INBOX_LIMIT))
                .thenReturn(inbox);

        new StubNotificationServlet(service).doGet(request, response);

        InOrder order = inOrder(notificationDao, request);
        order.verify(notificationDao).markAllRead("P002");
        order.verify(notificationDao).byRecipient("P002", NotificationService.INBOX_LIMIT);
        order.verify(request).setAttribute(NotificationBadgeFilter.ATTR_UNREAD, 0);
        order.verify(request).setAttribute(NotificationServlet.ATTR_NOTIFICATIONS, inbox);
        verify(session).removeAttribute(NotificationBadgeFilter.ATTR_CACHE_TIME);
        verify(session).removeAttribute(NotificationBadgeFilter.ATTR_CACHE_COUNT);
        verify(dispatcher).forward(request, response);
        verify(response, never()).sendError(anyInt());
        assertThat(NotificationServlet.PATH).isEqualTo("/notifications");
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
