package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ReportDao.ActiveReader;
import quanlythuvien.dao.ReportDao.InventoryRow;
import quanlythuvien.dao.ReportDao.OverdueLoan;
import quanlythuvien.dao.ReportDao.TopBook;
import quanlythuvien.service.ReportService;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the CSV body of every report route.
 * <p>
 * Kept separate from {@link ReportServlet} so the servlet stays under the PMD
 * class-complexity limit; the export always spans the full report
 * ({@link ReportService#MAX_LIMIT}) unless the caller passes an explicit
 * {@code limit}.
 * </p>
 */
final class ReportCsv {

    private static final Logger log = LoggerFactory.getLogger(ReportCsv.class);

    private static final String ROUTE_TOP_BOOKS = "top-books";
    private static final String ROUTE_OVERDUE = "overdue";
    private static final String ROUTE_ACTIVE_READERS = "active-readers";
    private static final String ROUTE_INVENTORY = "inventory";

    private ReportCsv() {
    }

    /**
     * Builds the header line and one line per row for the given route.
     *
     * @param route    report route name
     * @param service  report service
     * @param rawLimit limit parameter, may be {@code null}
     * @return CSV lines without line terminators
     */
    static List<String> lines(String route, ReportService service, String rawLimit) {
        List<String> lines = new ArrayList<>();
        switch (route) {
            case ROUTE_TOP_BOOKS -> topBooks(lines, service, rawLimit);
            case ROUTE_OVERDUE -> overdue(lines, service);
            case ROUTE_ACTIVE_READERS -> activeReaders(lines, service, rawLimit);
            case ROUTE_INVENTORY -> inventory(lines, service);
            default -> log.debug("No CSV export for route '{}'", route);
        }
        return lines;
    }

    private static void topBooks(List<String> lines, ReportService service, String rawLimit) {
        lines.add(csvLine("documentId", "title", "docType", "loanCount"));
        for (TopBook row : service.topBooks(exportLimit(rawLimit))) {
            lines.add(csvLine(row.documentId(), row.title(), row.docType(),
                    Long.toString(row.loanCount())));
        }
    }

    private static void overdue(List<String> lines, ReportService service) {
        lines.add(csvLine("loanId", "readerId", "readerName", "cardNumber", "title",
                "barcode", "dueDate", "status", "daysLate"));
        for (OverdueLoan row : service.overdue()) {
            lines.add(csvLine(row.loanId(), row.readerId(), row.readerName(),
                    row.cardNumber(), row.title(), row.barcode(),
                    row.dueDate().toString(), row.status().name(),
                    Integer.toString(row.daysLate())));
        }
    }

    private static void activeReaders(List<String> lines, ReportService service, String rawLimit) {
        lines.add(csvLine("readerId", "fullName", "cardNumber", "loanCount"));
        for (ActiveReader row : service.activeReaders(exportLimit(rawLimit))) {
            lines.add(csvLine(row.readerId(), row.fullName(), row.cardNumber(),
                    Long.toString(row.loanCount())));
        }
    }

    private static void inventory(List<String> lines, ReportService service) {
        lines.add(csvLine("documentId", "title", "docType", "totalCopies",
                "availableCopies", "onLoanCopies"));
        for (InventoryRow row : service.inventory()) {
            lines.add(csvLine(row.documentId(), row.title(), row.docType(),
                    Long.toString(row.totalCopies()),
                    Long.toString(row.availableCopies()),
                    Long.toString(row.onLoanCopies())));
        }
    }

    private static int exportLimit(String rawLimit) {
        if (rawLimit == null || rawLimit.isBlank()) {
            return ReportService.MAX_LIMIT;
        }
        try {
            int limit = Integer.parseInt(rawLimit.trim());
            return limit > 0 ? ReportService.clampLimit(limit) : ReportService.MAX_LIMIT;
        } catch (NumberFormatException e) {
            log.debug("Ignoring invalid limit parameter '{}'", rawLimit);
            return ReportService.MAX_LIMIT;
        }
    }

    private static String csvLine(String... values) {
        List<String> fields = new ArrayList<>(values.length);
        for (String value : values) {
            fields.add(csvField(value));
        }
        return String.join(",", fields);
    }

    /**
     * Escapes one CSV field and neutralises spreadsheet formulas.
     *
     * @param value raw value, may be {@code null}
     * @return escaped field
     */
    static String csvField(String value) {
        if (value == null) {
            return "";
        }
        String safe = value;
        int firstMeaningful = 0;
        while (firstMeaningful < safe.length()
                && Character.isWhitespace(safe.charAt(firstMeaningful))) {
            firstMeaningful++;
        }
        if (firstMeaningful < safe.length()
                && "=+-@\t\r".indexOf(safe.charAt(firstMeaningful)) >= 0) {
            safe = "'" + safe;
        }
        boolean quote = safe.indexOf(',') >= 0 || safe.indexOf('"') >= 0
                || safe.indexOf('\n') >= 0 || safe.indexOf('\r') >= 0;
        if (!quote) {
            return safe;
        }
        return '"' + safe.replace("\"", "\"\"") + '"';
    }
}
