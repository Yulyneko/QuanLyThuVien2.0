package quanlythuvien.service;

import quanlythuvien.dao.ReportDao;
import quanlythuvien.dao.ReportDao.ActiveReader;
import quanlythuvien.dao.ReportDao.InventoryRow;
import quanlythuvien.dao.ReportDao.OverdueLoan;
import quanlythuvien.dao.ReportDao.TopBook;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.Page;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Business rules for the librarian reports.
 * <p>
 * The service owns the clock so overdue rows follow {@link ClockProvider}, the
 * same source as checkout and fine assessment, clamps every caller supplied
 * limit before reaching the DAO, and keeps report paging in SQL through the
 * DAO's {@code LIMIT}/{@code OFFSET} queries and row counts.
 * </p>
 */
public final class ReportService {

    /** Default number of rows on a report page. */
    public static final int DEFAULT_PAGE_SIZE = 20;

    /** Default row limit for the top-book and active-reader previews. */
    public static final int DEFAULT_LIMIT = 10;

    /** Hard cap for a caller supplied limit. */
    public static final int MAX_LIMIT = 100;

    private final ReportDao reportDao;
    private final ClockProvider clock;

    /**
     * Creates the service.
     *
     * @param reportDao read-only report queries
     * @param clock     clock that decides which loans are overdue
     */
    public ReportService(ReportDao reportDao, ClockProvider clock) {
        this.reportDao = Objects.requireNonNull(reportDao, "reportDao");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Documents with the most loans.
     *
     * @param limit maximum rows, clamped to 1..{@link #MAX_LIMIT}
     * @return rows ordered by loan count descending
     */
    public List<TopBook> topBooks(int limit) {
        return reportDao.topBooks(clampLimit(limit));
    }

    /**
     * Loans still out and past their due date by the service clock.
     *
     * @return overdue rows ordered by due date
     */
    public List<OverdueLoan> overdue() {
        LocalDate today = clock.today();
        return reportDao.overdue(today).stream()
                .filter(row -> row.dueDate().isBefore(today))
                .filter(row -> row.status() == LoanStatus.BORROWED
                        || row.status() == LoanStatus.OVERDUE)
                .toList();
    }

    /**
     * Readers with the most loans.
     *
     * @param limit maximum rows, clamped to 1..{@link #MAX_LIMIT}
     * @return rows ordered by loan count descending
     */
    public List<ActiveReader> activeReaders(int limit) {
        return reportDao.activeReaders(clampLimit(limit));
    }

    /**
     * Copy counts per document.
     *
     * @return inventory rows ordered by title
     */
    public List<InventoryRow> inventory() {
        return reportDao.inventory();
    }

    /**
     * One page of the top-books report.
     *
     * @param page 1-based page number
     * @param size requested page size
     * @return page of rows
     */
    public Page<TopBook> topBooksPage(int page, int size) {
        int pageSize = pageSize(size);
        long total = reportDao.countTopBooks();
        int pageNumber = pageNumber(page, pageSize, total);
        List<TopBook> rows = total == 0
                ? List.of()
                : reportDao.topBooksPage(pageSize, offset(pageNumber, pageSize));
        return new Page<>(rows, pageNumber, pageSize, total);
    }

    /**
     * One page of the overdue report.
     *
     * @param page 1-based page number
     * @param size requested page size
     * @return page of rows
     */
    public Page<OverdueLoan> overduePage(int page, int size) {
        int pageSize = pageSize(size);
        LocalDate today = clock.today();
        long total = reportDao.countOverdue(today);
        int pageNumber = pageNumber(page, pageSize, total);
        List<OverdueLoan> rows = total == 0
                ? List.of()
                : reportDao.overduePage(today, pageSize, offset(pageNumber, pageSize));
        return new Page<>(rows, pageNumber, pageSize, total);
    }

    private static int pageSize(int size) {
        return size > 0 ? Math.min(size, MAX_LIMIT) : DEFAULT_PAGE_SIZE;
    }

    private static int pageNumber(int page, int pageSize, long total) {
        long maxPage = total > 0 ? (total + pageSize - 1) / pageSize : 1;
        return (int) Math.min(Math.max(page, 1), maxPage);
    }

    private static int offset(int pageNumber, int pageSize) {
        return (int) Math.min(((long) pageNumber - 1) * pageSize, Integer.MAX_VALUE);
    }

    /**
     * Clamps a caller supplied limit.
     *
     * @param limit requested limit
     * @return limit in 1..{@link #MAX_LIMIT}
     */
    public static int clampLimit(int limit) {
        return Math.max(1, Math.min(limit, MAX_LIMIT));
    }
}
