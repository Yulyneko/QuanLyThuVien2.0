package quanlythuvien.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * One reservation row joined with the reader card and the reserved document.
 *
 * @param reservationId   reservation primary key
 * @param readerId        reserving reader
 * @param readerName      reader full name
 * @param cardNumber      reader card code
 * @param documentId      reserved document
 * @param documentTitle   document title
 * @param reservationDate queue entry timestamp
 * @param holdExpiresAt   hold deadline, {@code null} while no copy is available
 * @param status          current reservation status
 */
public record ReservationSummary(
        String reservationId,
        String readerId,
        String readerName,
        String cardNumber,
        String documentId,
        String documentTitle,
        LocalDateTime reservationDate,
        LocalDateTime holdExpiresAt,
        ReservationStatus status) {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    // Bean-style getters for JSP EL 3.0.

    /** @return reservation primary key */
    public String getReservationId() {
        return reservationId;
    }

    /** @return reserving reader id */
    public String getReaderId() {
        return readerId;
    }

    /** @return reader full name */
    public String getReaderName() {
        return readerName;
    }

    /** @return reader card code */
    public String getCardNumber() {
        return cardNumber;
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
    /** @return hold deadline formatted as {@code dd/MM/yyyy HH:mm} */
    public String getHoldExpiresAtText() {
        return format(holdExpiresAt);
    }

    /** @return current reservation status */
    public ReservationStatus getStatus() {
        return status;
    }

    /** @return Vietnamese status label */
    public String getStatusLabel() {
        return status == null ? "" : status.label();
    }

    /** @return true when the row can still be cancelled */
    public boolean isCancellable() {
        return status == ReservationStatus.PENDING;
    }

    private static String format(LocalDateTime value) {
        return value == null ? "" : DATE_TIME.format(value);
    }
}
