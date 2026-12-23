package quanlythuvien.dao;

import quanlythuvien.model.NotificationItem;

import java.util.List;

/**
 * Read/write side of {@code notification_log} for the recipient's inbox.
 */
public interface NotificationDao {

    /**
     * Lists the newest notifications addressed to one person.
     *
     * @param personId recipient primary key
     * @param limit    maximum number of rows
     * @return notifications newest first, empty when the person has none
     */
    List<NotificationItem> byRecipient(String personId, int limit);

    /**
     * Counts unread notifications addressed to one person.
     *
     * @param personId recipient primary key
     * @return number of unread rows
     */
    int countUnread(String personId);

    /**
     * Marks every unread notification of one person as read.
     *
     * @param personId recipient primary key
     * @return number of rows changed
     */
    int markAllRead(String personId);
}
