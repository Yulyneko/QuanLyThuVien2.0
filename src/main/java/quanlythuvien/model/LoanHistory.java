package quanlythuvien.model;

import java.time.LocalDate;

/**
 * One row of a reader's loan history, read from {@code loan} joined with the
 * copy and its document.
 *
 * @param id            loan primary key
 * @param documentTitle title of the borrowed document
 * @param borrowDate    checkout date
 * @param dueDate       due date
 * @param returnDate    return date, may be {@code null}
 * @param status        current loan status
 */
public record LoanHistory(
        String id,
        String documentTitle,
        LocalDate borrowDate,
        LocalDate dueDate,
        LocalDate returnDate,
        LoanStatus status) {

    /** @return loan primary key */
    public String getId() {
        return id;
    }

    /** @return borrowed document title */
    public String getDocumentTitle() {
        return documentTitle;
    }

    /** @return checkout date */
    public LocalDate getBorrowDate() {
        return borrowDate;
    }

    /** @return due date */
    public LocalDate getDueDate() {
        return dueDate;
    }

    /** @return return date, may be {@code null} */
    public LocalDate getReturnDate() {
        return returnDate;
    }

    /** @return loan status */
    public LoanStatus getStatus() {
        return status;
    }

    /** @return Vietnamese status label */
    public String getStatusLabel() {
        return status == null ? "" : status.label();
    }
}
