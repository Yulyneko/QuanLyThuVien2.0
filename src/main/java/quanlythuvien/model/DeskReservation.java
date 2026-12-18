package quanlythuvien.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Reserved document shown at the service desk together with whether a copy
 * can be handed over right now.
 *
 * @param reservationId   reservation primary key
 * @param documentId      reserved document
 * @param documentTitle   document title
 * @param reservationDate queue entry timestamp
 * @param holdExpiresAt   hold deadline, {@code null} while waiting for a copy
 * @param ready           true when the desk may hand a copy over now
 * @param stateLabel      Vietnamese state shown next to the checkbox
 */
public record DeskReservation(
        String reservationId,
        String documentId,
        String documentTitle,
        LocalDateTime reservationDate,
        LocalDateTime holdExpiresAt,
        boolean ready,
        String stateLabel) {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /** @return reservation primary key */
    public String getReservationId() {
        return reservationId;
    }

    /** @return reserved document id */
    public String getDocumentId() {
        return documentId;
    }

    /** @return document title */
    public String getDocumentTitle() {
        return documentTitle;
    }

    /** @return queue entry timestamp */
    public LocalDateTime getReservationDate() {
        return reservationDate;
    }

    /** @return hold deadline, may be {@code null} */
    public LocalDateTime getHoldExpiresAt() {
        return holdExpiresAt;
    }

    /** @return queue entry time formatted as {@code dd/MM/yyyy HH:mm} */
    public String getReservationDateText() {
        return format(reservationDate);
    }

    /** @return hold deadline formatted as {@code dd/MM/yyyy HH:mm}, empty when none */
    public String getHoldExpiresAtText() {
        return format(holdExpiresAt);
    }

    /** @return true when the desk may hand a copy over now */
    public boolean isReady() {
        return ready;
    }

    /** @return Vietnamese state shown next to the checkbox */
    public String getStateLabel() {
        return stateLabel;
    }

    private static String format(LocalDateTime value) {
        return value == null ? "" : DATE_TIME.format(value);
    }
}
