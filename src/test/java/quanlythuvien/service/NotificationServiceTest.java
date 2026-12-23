package quanlythuvien.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.NotificationDao;
import quanlythuvien.model.NotificationItem;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("NotificationService - inbox rules")
class NotificationServiceTest {

    private NotificationDao dao;
    private NotificationService service;

    @BeforeEach
    void setUp() {
        dao = mock(NotificationDao.class);
        service = new NotificationService(dao);
    }

    @Test
    @DisplayName("blank person id returns empty without querying")
    void inbox_BlankId_ReturnsEmpty() {
        assertThat(service.inbox(null)).isEmpty();
        assertThat(service.inbox("   ")).isEmpty();
    }

    @Test
    @DisplayName("inbox trims the recipient and uses the page limit")
    void inbox_TrimsRecipient() {
        List<NotificationItem> items = List.of(new NotificationItem(1L, "RESERVATION_READY",
                "Tiêu đề", "Nội dung", false, LocalDateTime.of(2026, 12, 20, 8, 0)));
        when(dao.byRecipient("P002", NotificationService.INBOX_LIMIT)).thenReturn(items);

        assertThat(service.inbox("  P002 ")).isEqualTo(items);
        verify(dao).byRecipient("P002", NotificationService.INBOX_LIMIT);
    }

    @Test
    @DisplayName("blank person id has zero unread notifications")
    void unreadCount_BlankId_ReturnsZero() {
        assertThat(service.unreadCount(null)).isZero();
        assertThat(service.unreadCount("   ")).isZero();
        verifyNoInteractions(dao);
    }

    @Test
    @DisplayName("unreadCount trims the recipient")
    void unreadCount_TrimsRecipient() {
        when(dao.countUnread("P002")).thenReturn(3);

        assertThat(service.unreadCount("  P002 ")).isEqualTo(3);
        verify(dao).countUnread("P002");
    }

    @Test
    @DisplayName("markAllRead trims the recipient and reports changed rows")
    void markAllRead_TrimsRecipient() {
        when(dao.markAllRead("P002")).thenReturn(2);

        assertThat(service.markAllRead("  P002 ")).isEqualTo(2);
        verify(dao).markAllRead("P002");
    }

    @Test
    @DisplayName("blank person id marks nothing")
    void markAllRead_BlankId_ReturnsZero() {
        assertThat(service.markAllRead(null)).isZero();
        assertThat(service.markAllRead("   ")).isZero();
        verifyNoInteractions(dao);
    }
}
