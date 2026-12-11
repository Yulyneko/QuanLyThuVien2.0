package quanlythuvien.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.model.Notification;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Fan-out hub for library notifications.
 * <p>
 * The observer list is copy-on-write so subscribing and unsubscribing are safe
 * while a notification is being delivered. A subscriber that throws does not
 * stop the others: the failure is logged and delivery continues.
 * </p>
 */
public final class NotificationCenter {

    private static final Logger log = LoggerFactory.getLogger(NotificationCenter.class);

    private static final NotificationCenter SHARED = new NotificationCenter();

    private final List<LibraryObserver> observers = new CopyOnWriteArrayList<>();

    private NotificationCenter() {
    }

    /**
     * Creates an isolated center, useful for tests and short-lived wiring.
     *
     * @return new center with no observers
     */
    public static NotificationCenter create() {
        return new NotificationCenter();
    }

    /**
     * Process-wide center used by production wiring.
     *
     * @return shared notification center
     */
    public static NotificationCenter shared() {
        return SHARED;
    }

    /**
     * Registers an observer.
     *
     * @param observer observer to add
     */
    public void subscribe(LibraryObserver observer) {
        observers.add(Objects.requireNonNull(observer, "observer"));
    }

    /**
     * Removes an observer; unknown observers are ignored.
     *
     * @param observer observer to remove
     */
    public void unsubscribe(LibraryObserver observer) {
        observers.remove(observer);
    }

    /**
     * Delivers a notification to every registered observer.
     *
     * @param notification event to publish
     */
    public void publish(Notification notification) {
        Objects.requireNonNull(notification, "notification");
        for (LibraryObserver observer : observers) {
            try {
                observer.onNotification(notification);
            } catch (RuntimeException e) {
                log.warn("Observer failed for notification {}", notification.eventType(), e);
            }
        }
    }
}
