package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.JdbcReportDao;
import quanlythuvien.dao.ReportDao.ActiveReader;
import quanlythuvien.dao.ReportDao.InventoryRow;
import quanlythuvien.dao.ReportDao.OverdueLoan;
import quanlythuvien.dao.ReportDao.TopBook;
import quanlythuvien.model.Page;
import quanlythuvien.service.ClockProvider;
import quanlythuvien.service.ReportService;
import quanlythuvien.util.DatabaseConnection;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

/**
 * Librarian reports at {@code /librarian/reports}: top books, overdue loans,
 * active readers and inventory. Every route also supports
 * {@code ?format=csv} for a plain downloadable file.
 */
public class ReportServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(ReportServlet.class);

    static final String VIEW_INDEX = "/WEB-INF/views/report/index.jsp";
    static final String VIEW_TOP_BOOKS = "/WEB-INF/views/report/top-books.jsp";
    static final String VIEW_OVERDUE = "/WEB-INF/views/report/overdue.jsp";
    static final String VIEW_ACTIVE_READERS = "/WEB-INF/views/report/active-readers.jsp";
    static final String VIEW_INVENTORY = "/WEB-INF/views/report/inventory.jsp";

    private static final String ROUTE_INDEX = "index";
    private static final String ROUTE_TOP_BOOKS = "top-books";
    private static final String ROUTE_OVERDUE = "overdue";
    private static final String ROUTE_ACTIVE_READERS = "active-readers";
    private static final String ROUTE_INVENTORY = "inventory";

    private static final String PARAM_FORMAT = "format";
    private static final String PARAM_PAGE = "page";
    private static final String PARAM_LIMIT = "limit";
    private static final String FORMAT_CSV = "csv";

    private static final String ATTR_RESULT = "result";
    private static final String ATTR_TOTAL_PAGES = "totalPages";
    private static final String ATTR_OVERDUE_COUNT = "overdueCount";
    private static final String ATTR_TOP_BOOKS = "topBooks";
    private static final String ATTR_ACTIVE_READERS = "activeReaders";
    private static final String ATTR_READERS = "readers";
    private static final String ATTR_INVENTORY = "inventory";

    private static final int PREVIEW_SIZE = 5;

    /**
     * Report service for this request. Constructed per request so the servlet
     * holds no non-serializable state; unit tests override it with a fake DAO.
     *
     * @return report service backed by the pooled database
     */
    protected ReportService reportService() {
        ConnectionProvider provider = () -> DatabaseConnection.getInstance().getConnection();
        return new ReportService(new JdbcReportDao(provider), ClockProvider.system());
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String path = request.getPathInfo();
        try {
            ReportService service = reportService();
            if (FORMAT_CSV.equalsIgnoreCase(request.getParameter(PARAM_FORMAT))) {
                exportCsv(request, response, service, path);
                return;
            }
            render(request, response, service, path);
        } catch (DataAccessException e) {
            log.error("Report request failed for path {}", path, e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void render(HttpServletRequest request, HttpServletResponse response,
                        ReportService service, String path)
            throws ServletException, IOException {
        String route = route(path);
        switch (route) {
            case ROUTE_INDEX -> showIndex(request, response, service);
            case ROUTE_TOP_BOOKS -> showTopBooks(request, response, service);
            case ROUTE_OVERDUE -> showOverdue(request, response, service);
            case ROUTE_ACTIVE_READERS -> showActiveReaders(request, response, service);
            case ROUTE_INVENTORY -> showInventory(request, response, service);
            default -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private static void showIndex(HttpServletRequest request, HttpServletResponse response,
                                  ReportService service)
            throws ServletException, IOException {
        request.setAttribute(ATTR_OVERDUE_COUNT, (long) service.overdue().size());
        request.setAttribute(ATTR_TOP_BOOKS, service.topBooks(PREVIEW_SIZE));
        request.setAttribute(ATTR_ACTIVE_READERS, service.activeReaders(PREVIEW_SIZE));
        request.getRequestDispatcher(VIEW_INDEX).forward(request, response);
    }

    private static void showTopBooks(HttpServletRequest request, HttpServletResponse response,
                                     ReportService service)
            throws ServletException, IOException {
        Page<TopBook> result = service.topBooksPage(
                parsePage(request.getParameter(PARAM_PAGE)), ReportService.DEFAULT_PAGE_SIZE);
        forwardPage(request, response, result, VIEW_TOP_BOOKS);
    }

    private static void showOverdue(HttpServletRequest request, HttpServletResponse response,
                                    ReportService service)
            throws ServletException, IOException {
        Page<OverdueLoan> result = service.overduePage(
                parsePage(request.getParameter(PARAM_PAGE)), ReportService.DEFAULT_PAGE_SIZE);
        forwardPage(request, response, result, VIEW_OVERDUE);
    }

    private static void showActiveReaders(HttpServletRequest request,
                                          HttpServletResponse response, ReportService service)
            throws ServletException, IOException {
        request.setAttribute(ATTR_READERS,
                service.activeReaders(parseLimit(request.getParameter(PARAM_LIMIT))));
        request.getRequestDispatcher(VIEW_ACTIVE_READERS).forward(request, response);
    }

    private static void showInventory(HttpServletRequest request, HttpServletResponse response,
                                      ReportService service)
            throws ServletException, IOException {
        request.setAttribute(ATTR_INVENTORY, service.inventory());
        request.getRequestDispatcher(VIEW_INVENTORY).forward(request, response);
    }

    private static void forwardPage(HttpServletRequest request, HttpServletResponse response,
                                    Page<?> result, String view)
            throws ServletException, IOException {
        request.setAttribute(ATTR_RESULT, result);
        request.setAttribute(ATTR_TOTAL_PAGES, totalPages(result.total(), result.size()));
        request.getRequestDispatcher(view).forward(request, response);
    }

    @SuppressWarnings("PMD.CloseResource") // The container owns the servlet response writer.
    private void exportCsv(HttpServletRequest request, HttpServletResponse response,
                           ReportService service, String path) throws IOException {
        String route = route(path);
        if (route.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        List<String> lines = csvLines(route, service, request.getParameter(PARAM_LIMIT));
        response.setContentType("text/csv;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"" + route + ".csv\"");
        PrintWriter writer = response.getWriter();
        for (String line : lines) {
            writer.print(line);
            writer.print('\n');
        }
    }

    private static List<String> csvLines(String route, ReportService service, String rawLimit) {
        List<String> lines = new ArrayList<>();
        switch (route) {
            case ROUTE_TOP_BOOKS -> {
                lines.add(csvLine("documentId", "title", "docType", "loanCount"));
                for (TopBook row : service.topBooks(parseLimit(rawLimit))) {
                    lines.add(csvLine(row.documentId(), row.title(), row.docType(),
                            Long.toString(row.loanCount())));
                }
            }
            case ROUTE_OVERDUE -> {
                lines.add(csvLine("loanId", "readerId", "readerName", "cardNumber", "title",
                        "barcode", "dueDate", "status", "daysLate"));
                for (OverdueLoan row : service.overdue()) {
                    lines.add(csvLine(row.loanId(), row.readerId(), row.readerName(),
                            row.cardNumber(), row.title(), row.barcode(),
                            row.dueDate().toString(), row.status().name(),
                            Integer.toString(row.daysLate())));
                }
            }
            case ROUTE_ACTIVE_READERS -> {
                lines.add(csvLine("readerId", "fullName", "cardNumber", "loanCount"));
                for (ActiveReader row : service.activeReaders(parseLimit(rawLimit))) {
                    lines.add(csvLine(row.readerId(), row.fullName(), row.cardNumber(),
                            Long.toString(row.loanCount())));
                }
            }
            case ROUTE_INVENTORY -> {
                lines.add(csvLine("documentId", "title", "docType", "totalCopies",
                        "availableCopies", "onLoanCopies"));
                for (InventoryRow row : service.inventory()) {
                    lines.add(csvLine(row.documentId(), row.title(), row.docType(),
                            Long.toString(row.totalCopies()),
                            Long.toString(row.availableCopies()),
                            Long.toString(row.onLoanCopies())));
                }
            }
            default -> {
                // Index has no tabular export; the caller answers 404 before here.
            }
        }
        return lines;
    }

    private static String csvLine(String... values) {
        List<String> fields = new ArrayList<>(values.length);
        for (String value : values) {
            fields.add(csvField(value));
        }
        return String.join(",", fields);
    }

    /**
     * Escapes one CSV field when it contains a comma, quote or line break.
     *
     * @param value raw value, may be {@code null}
     * @return escaped field
     */
    static String csvField(String value) {
        if (value == null) {
            return "";
        }
        boolean quote = value.indexOf(',') >= 0 || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0;
        if (!quote) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }

    private static String route(String pathInfo) {
        if (pathInfo == null || pathInfo.isBlank() || "/".equals(pathInfo)) {
            return ROUTE_INDEX;
        }
        String path = pathInfo.endsWith("/")
                ? pathInfo.substring(0, pathInfo.length() - 1)
                : pathInfo;
        return switch (path) {
            case "/top-books" -> ROUTE_TOP_BOOKS;
            case "/overdue" -> ROUTE_OVERDUE;
            case "/active-readers" -> ROUTE_ACTIVE_READERS;
            case "/inventory" -> ROUTE_INVENTORY;
            default -> "";
        };
    }

    private static int parsePage(String rawPage) {
        if (rawPage == null || rawPage.isBlank()) {
            return 1;
        }
        try {
            return Math.max(Integer.parseInt(rawPage.trim()), 1);
        } catch (NumberFormatException e) {
            log.debug("Ignoring invalid page parameter '{}'", rawPage);
            return 1;
        }
    }

    private static int parseLimit(String rawLimit) {
        if (rawLimit == null || rawLimit.isBlank()) {
            return ReportService.DEFAULT_LIMIT;
        }
        try {
            int limit = Integer.parseInt(rawLimit.trim());
            return limit > 0 ? ReportService.clampLimit(limit) : ReportService.DEFAULT_LIMIT;
        } catch (NumberFormatException e) {
            log.debug("Ignoring invalid limit parameter '{}'", rawLimit);
            return ReportService.DEFAULT_LIMIT;
        }
    }

    private static int totalPages(long total, int size) {
        if (total <= 0 || size <= 0) {
            return 1;
        }
        return (int) Math.max(1L, (total + size - 1L) / size);
    }
}
