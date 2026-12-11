package quanlythuvien.dao;

import quanlythuvien.model.LoanStatus;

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
     * Loans whose due date is before the supplied date and that are still out.
     *
     * @param today current date from the service clock
     * @return rows ordered by due date and loan id
     */
    List<OverdueLoan> overdue(LocalDate today);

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

    /**
     * One row of the top-books report.
     *
     * @param documentId document primary key
     * @param title      document title
     * @param docType    document type
     * @param loanCount  number of loans for every copy of the document
     */
    record TopBook(String documentId, String title, String docType, long loanCount) {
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
    }
}
