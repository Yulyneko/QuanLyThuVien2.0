package quanlythuvien.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.Notification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Observer fan-out rules: every subscriber is called, one failing subscriber
 * cannot stop the rest, and unsubscribing stops delivery.
 */
@DisplayName("NotificationCenter - phat thong bao cho observer")
class NotificationCenterTest {

    private static final LocalDateTime AT = LocalDateTime.of(2026, 12, 11, 9, 0);

    @Test
    @DisplayName("publish goi moi observer da dang ky")
    void publish_CallsEverySubscriber() {
        NotificationCenter center = NotificationCenter.create();
        List<String> seen = new ArrayList<>();
        center.subscribe(notification -> seen.add("first:" + notification.eventType()));
        center.subscribe(notification -> seen.add("second:" + notification.eventType()));

        center.publish(new Notification("CHECKOUT", "Phiếu mượn mới", AT));

        assertThat(seen).containsExactly("first:CHECKOUT", "second:CHECKOUT");
    }

    @Test
    @DisplayName("mot observer nem loi khong chan observer khac")
    void publish_ThrowingSubscriber_DoesNotStopOthers() {
        NotificationCenter center = NotificationCenter.create();
        List<String> seen = new ArrayList<>();
        center.subscribe(notification -> {
            throw new IllegalStateException("observer hỏng");
        });
        center.subscribe(notification -> seen.add(notification.message()));

        assertThatCode(() -> center.publish(new Notification("FINE_PAID", "Đã thu phạt", AT)))
                .doesNotThrowAnyException();
        assertThat(seen).containsExactly("Đã thu phạt");
    }

    @Test
    @DisplayName("unsubscribe dung nhan thong bao")
    void unsubscribe_StopsDelivery() {
        NotificationCenter center = NotificationCenter.create();
        List<String> seen = new ArrayList<>();
        LibraryObserver observer = notification -> seen.add(notification.eventType());
        center.subscribe(observer);

        center.unsubscribe(observer);
        center.publish(new Notification("CHECKOUT", "Không còn nhận", AT));

        assertThat(seen).isEmpty();
    }
}
