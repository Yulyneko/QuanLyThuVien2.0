package quanlythuvien.service;

import quanlythuvien.model.Notification;

/**
 * Receives library notifications from {@link NotificationCenter}.
 */
@FunctionalInterface
public interface LibraryObserver {

    /**
     * Handles one published notification.
     *
     * @param notification event to handle
     */
    void onNotification(Notification notification);
}
