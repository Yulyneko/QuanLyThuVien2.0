package quanlythuvien.dao;

import quanlythuvien.model.LoanStatus;
import quanlythuvien.service.doctype.DocumentTypes;

import java.time.LocalDate;
import java.util.List;

/**
 * Read-only queries behind the librarian report screens.
 * <p>
 * Every statement is parameterised and every result has a deterministic order,
 * so paging and CSV export always see the same rows.
 * </p>
 */
public interface ReportDao {

    /**
     * Documents with the most loans.
     *
     * @param limit maximum rows
     * @return rows ordered by loan count descending, then title and id
     */
    List<TopBook> topBooks(int limit);

    /**
     * One page of the top-books report.
     *
     * @param limit  maximum rows on the page
     * @param offset number of leading rows to skip, non-negative
     * @return rows ordered by loan count descending, then title and id
     */
    default List<TopBook> topBooksPage(int limit, int offset) {
        return slice(topBooks(limit + offset), limit, offset);
    }

    /**
     * Total number of documents in the top-books report.
     *
     * @return row count of the full report
     */
    default long countTopBooks() {
        return topBooks(Integer.MAX_VALUE).size();
    }

    /**
     * Loans whose due date is before the supplied date and that are still out.
     *
     * @param today current date from the service clock
     * @return rows ordered by due date and loan id
     */
    List<OverdueLoan> overdue(LocalDate today);

    /**
     * One page of the overdue report.
     *
     * @param today  current date from the service clock
     * @param limit  maximum rows on the page
     * @param offset number of leading rows to skip, non-negative
     * @return rows ordered by due date and loan id
     */
    default List<OverdueLoan> overduePage(LocalDate today, int limit, int offset) {
        return slice(overdue(today), limit, offset);
    }

    /**
     * Total number of overdue loans for the supplied date.
     *
     * @param today current date from the service clock
     * @return row count of the full overdue report
     */
    default long countOverdue(LocalDate today) {
        return overdue(today).size();
    }

    /**
     * Readers with the most loans.
     *
     * @param limit maximum rows
     * @return rows ordered by loan count descending, then name and id
     */
    List<ActiveReader> activeReaders(int limit);

    /**
     * Copy counts per document.
     *
     * @return rows ordered by title and document id
     */
    List<InventoryRow> inventory();

    private static <T> List<T> slice(List<T> rows, int limit, int offset) {
        int from = Math.min(Math.max(offset, 0), rows.size());
        int to = Math.min(from + Math.max(limit, 0), rows.size());
        return rows.subList(from, to);
    }

    /**
     * One row of the top-books report.
     *
     * @param documentId document primary key
     * @param title      document title
     * @param docType    document type
     * @param loanCount  number of loans for every copy of the document
     */
    record TopBook(String documentId, String title, String docType, long loanCount) {

        /** @return document primary key, exposed as {@code documentId} to EL */
        public String getDocumentId() {
            return documentId;
        }

        /** @return document title, exposed as {@code title} to EL */
        public String getTitle() {
            return title;
        }

        /** @return document type, exposed as {@code docType} to EL */
        public String getDocType() {
            return docType;
        }

        /** @return Vietnamese document type label, exposed as {@code docTypeLabel} to EL */
        public String getDocTypeLabel() {
            return DocumentTypes.labelOf(docType);
        }

        /** @return number of loans, exposed as {@code loanCount} to EL */
        public long getLoanCount() {
            return loanCount;
        }
    }

    /**
     * One row of the overdue report.
     *
     * @param loanId       loan primary key
     * @param readerId     reader primary key
     * @param readerName   reader full name
     * @param cardNumber   reader card number, may be {@code null}
     * @param title        document title
     * @param barcode      copy barcode
     * @param dueDate      date the loan was due
     * @param status       current loan status
     * @param daysLate     whole days past the due date
     */
    record OverdueLoan(String loanId, String readerId, String readerName, String cardNumber,
                       String title, String barcode, LocalDate dueDate, LoanStatus status,
                       int daysLate) {

        /** @return loan primary key, exposed as {@code loanId} to EL */
        public String getLoanId() {
            return loanId;
        }

        /** @return reader primary key, exposed as {@code readerId} to EL */
        public String getReaderId() {
            return readerId;
        }

        /** @return reader full name, exposed as {@code readerName} to EL */
        public String getReaderName() {
            return readerName;
        }

        /** @return card number, exposed as {@code cardNumber} to EL */
        public String getCardNumber() {
            return cardNumber;
        }

        /** @return document title, exposed as {@code title} to EL */
        public String getTitle() {
            return title;
        }

        /** @return copy barcode, exposed as {@code barcode} to EL */
        public String getBarcode() {
            return barcode;
        }

        /** @return due date, exposed as {@code dueDate} to EL */
        public LocalDate getDueDate() {
            return dueDate;
        }

        /** @return loan status, exposed as {@code status} to EL */
        public LoanStatus getStatus() {
            return status;
        }

        /** @return Vietnamese loan status label, exposed as {@code statusLabel} to EL */
        public String getStatusLabel() {
            return status == null ? "" : status.label();
        }

        /** @return whole days late, exposed as {@code daysLate} to EL */
        public int getDaysLate() {
            return daysLate;
        }
    }

    /**
     * One row of the active-readers report.
     *
     * @param readerId  reader primary key
     * @param fullName  reader full name
     * @param cardNumber reader card number, may be {@code null}
     * @param loanCount number of loans taken by the reader
     */
    record ActiveReader(String readerId, String fullName, String cardNumber, long loanCount) {

        /** @return reader primary key, exposed as {@code readerId} to EL */
        public String getReaderId() {
            return readerId;
        }

        /** @return reader full name, exposed as {@code fullName} to EL */
        public String getFullName() {
            return fullName;
        }

        /** @return card number, exposed as {@code cardNumber} to EL */
        public String getCardNumber() {
            return cardNumber;
        }

        /** @return number of loans, exposed as {@code loanCount} to EL */
        public long getLoanCount() {
            return loanCount;
        }
    }

    /**
     * One row of the inventory report.
     *
     * @param documentId      document primary key
     * @param title           document title
     * @param docType         document type
     * @param totalCopies     number of physical copies
     * @param availableCopies copies currently available
     * @param onLoanCopies    copies currently on loan
     */
    record InventoryRow(String documentId, String title, String docType, long totalCopies,
                        long availableCopies, long onLoanCopies) {

        /** @return document primary key, exposed as {@code documentId} to EL */
        public String getDocumentId() {
            return documentId;
        }

        /** @return document title, exposed as {@code title} to EL */
        public String getTitle() {
            return title;
        }

        /** @return document type, exposed as {@code docType} to EL */
        public String getDocType() {
            return docType;
        }

        /** @return Vietnamese document type label, exposed as {@code docTypeLabel} to EL */
        public String getDocTypeLabel() {
            return DocumentTypes.labelOf(docType);
        }

        /** @return number of physical copies, exposed as {@code totalCopies} to EL */
        public long getTotalCopies() {
            return totalCopies;
        }

        /** @return available copies, exposed as {@code availableCopies} to EL */
        public long getAvailableCopies() {
            return availableCopies;
        }

        /** @return copies on loan, exposed as {@code onLoanCopies} to EL */
        public long getOnLoanCopies() {
            return onLoanCopies;
        }
    }
}
