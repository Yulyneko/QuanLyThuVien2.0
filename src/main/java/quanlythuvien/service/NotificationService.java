package quanlythuvien.service;

import quanlythuvien.dao.NotificationDao;
import quanlythuvien.model.NotificationItem;

import java.util.List;
import java.util.Objects;

/**
 * Reads the signed-in user's notification inbox.
 */
public class NotificationService {

    /** Maximum number of notifications shown on the inbox page. */
    public static final int INBOX_LIMIT = 50;

    private final NotificationDao notificationDao;

    /**
     * Creates the service.
     *
     * @param notificationDao notification reader
     */
    public NotificationService(NotificationDao notificationDao) {
        this.notificationDao = Objects.requireNonNull(notificationDao, "notificationDao");
    }

    /**
     * Newest notifications addressed to one person.
     *
     * @param personId recipient primary key
     * @return notifications newest first, empty when the id is blank
     */
    public List<NotificationItem> inbox(String personId) {
        if (personId == null || personId.isBlank()) {
            return List.of();
        }
        return notificationDao.byRecipient(personId.trim(), INBOX_LIMIT);
    }

    /**
     * Number of unread notifications addressed to one person.
     *
     * @param personId recipient primary key
     * @return unread count, zero when the id is blank
     */
    public int unreadCount(String personId) {
        if (personId == null || personId.isBlank()) {
            return 0;
        }
        return notificationDao.countUnread(personId.trim());
    }

    /**
     * Marks every unread notification of one person as read.
     *
     * @param personId recipient primary key
     * @return number of rows changed, zero when the id is blank
     */
    public int markAllRead(String personId) {
        if (personId == null || personId.isBlank()) {
            return 0;
        }
        return notificationDao.markAllRead(personId.trim());
    }
}
