package quanlythuvien.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("NotificationItem - JSP EL bean accessors")
class NotificationItemTest {

    @Test
    @DisplayName("exposes JavaBean properties used by notification/list.jsp")
    void exposes_JavaBeanPropertiesUsedByJsp() throws Exception {
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 20, 9, 0);
        NotificationItem item = new NotificationItem(9L, "RESERVATION_READY",
                "Đặt trước sẵn sàng", "Giữ 72 giờ", false, createdAt);

        Map<String, PropertyDescriptor> props = Arrays.stream(
                        Introspector.getBeanInfo(NotificationItem.class).getPropertyDescriptors())
                .collect(Collectors.toMap(PropertyDescriptor::getName, d -> d));

        for (String name : new String[] {"id", "eventType", "title", "message", "read", "createdAt"}) {
            PropertyDescriptor descriptor = props.get(name);
            assertThat(descriptor).as("bean property %s", name).isNotNull();
            assertThat(descriptor.getReadMethod()).as("getter for %s", name).isNotNull();
        }

        assertThat(props.get("id").getReadMethod().invoke(item)).isEqualTo(9L);
        assertThat(props.get("eventType").getReadMethod().invoke(item)).isEqualTo("RESERVATION_READY");
        assertThat(props.get("title").getReadMethod().invoke(item)).isEqualTo("Đặt trước sẵn sàng");
        assertThat(props.get("message").getReadMethod().invoke(item)).isEqualTo("Giữ 72 giờ");
        assertThat(props.get("read").getReadMethod().invoke(item)).isEqualTo(false);
        assertThat(props.get("createdAt").getReadMethod().invoke(item)).isEqualTo(createdAt);
    }
}
