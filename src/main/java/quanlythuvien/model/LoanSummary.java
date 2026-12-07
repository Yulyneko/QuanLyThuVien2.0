package quanlythuvien.model;

import java.time.LocalDate;

/**
 * One loan row joined with its reader card and physical copy, used by the
 * librarian loan list and the reader self-service page.
 *
 * @param loanId        loan primary key
 * @param readerId      borrowing reader
 * @param readerName    reader full name
 * @param cardNumber    reader card code
 * @param copyId        physical copy
 * @param barcode       copy barcode
 * @param documentTitle title of the borrowed document
 * @param borrowDate    checkout date
 * @param dueDate       due date
 * @param returnDate    return date, may be {@code null}
 * @param status        current loan status
 */
public record LoanSummary(
        String loanId,
        String readerId,
        String readerName,
        String cardNumber,
        String copyId,
        String barcode,
        String documentTitle,
        LocalDate borrowDate,
        LocalDate dueDate,
        LocalDate returnDate,
        LoanStatus status) {

    // Bean-style getters for JSP EL 3.0.

    /** @return loan primary key */
    public String getLoanId() {
        return loanId;
    }

    /** @return borrowing reader id */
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

    /** @return physical copy id */
    public String getCopyId() {
        return copyId;
    }

    /** @return copy barcode */
    public String getBarcode() {
        return barcode;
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

    /** @return current loan status */
    public LoanStatus getStatus() {
        return status;
    }

    /** @return Vietnamese status label */
    public String getStatusLabel() {
        return status == null ? "" : status.label();
    }

    /** @return true when the reader may still request a return */
    public boolean isReturnable() {
        return status == LoanStatus.BORROWED || status == LoanStatus.OVERDUE;
    }

    /** @return true when the copy is waiting for inspection */
    public boolean isPendingInspection() {
        return status == LoanStatus.PENDING_INSPECTION;
    }
}
