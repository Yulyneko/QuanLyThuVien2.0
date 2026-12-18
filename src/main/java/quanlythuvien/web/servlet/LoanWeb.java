package quanlythuvien.web.servlet;

import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.dao.DeskDao;
import quanlythuvien.dao.JdbcAuditDao;
import quanlythuvien.dao.JdbcDeskDao;
import quanlythuvien.dao.JdbcFineDao;
import quanlythuvien.dao.JdbcLoanDao;
import quanlythuvien.dao.JdbcPersonDao;
import quanlythuvien.dao.JdbcReaderCodeDao;
import quanlythuvien.dao.JdbcReaderDao;
import quanlythuvien.dao.JdbcReservationDao;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.OptionRef;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.AuditService;
import quanlythuvien.service.ClockProvider;
import quanlythuvien.service.DeskService;
import quanlythuvien.service.FineService;
import quanlythuvien.service.LoanService;
import quanlythuvien.service.NotificationCenter;
import quanlythuvien.service.QrTokenService;
import quanlythuvien.service.ReaderCodeService;
import quanlythuvien.service.ReaderService;
import quanlythuvien.service.fine.PerDayFineStrategy;
import quanlythuvien.util.DatabaseConnection;
import quanlythuvien.web.SessionKeys;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Shared wiring, flash messages and pagination for the loan servlets.
 */
final class LoanWeb {

    static final String SESSION_FLASH = "loanFlash";
    static final String ATTR_FLASH = "flashMessage";
    static final String ATTR_ERROR = "errorMessage";
    static final int FIRST_PAGE = 1;

    private LoanWeb() {
    }

    /**
     * Builds a loan service backed by the pooled database.
     *
     * @return production service
     */
    static LoanService service() {
        ConnectionProvider provider = () -> DatabaseConnection.getInstance().getConnection();
        ClockProvider clock = ClockProvider.system();
        ReaderService readerService = new ReaderService(new JdbcPersonDao(provider),
                new JdbcReaderDao(provider), clock);
        return new LoanService(new QrTokenService(), readerService,
                new JdbcLoanDao(provider, new JdbcReservationDao(provider)),
                clock, fineService(), NotificationCenter.shared());
    }

    /**
     * Builds the service desk service backed by the pooled database.
     *
     * @return production desk service
     */
    static DeskService deskService() {
        ConnectionProvider provider = () -> DatabaseConnection.getInstance().getConnection();
        ClockProvider clock = ClockProvider.system();
        ReaderService readerService = new ReaderService(new JdbcPersonDao(provider),
                new JdbcReaderDao(provider), clock);
        ReaderCodeService readerCodes = new ReaderCodeService(
                new JdbcReaderCodeDao(provider), clock);
        DeskDao loanDao = new JdbcDeskDao(provider, new JdbcReservationDao(provider));
        return new DeskService(readerCodes, readerService, loanDao, clock,
                fineService(), NotificationCenter.shared());
    }

    /**
     * Builds a fine service backed by the pooled database.
     *
     * @return production service
     */
    static FineService fineService() {
        ConnectionProvider provider = () -> DatabaseConnection.getInstance().getConnection();
        return new FineService(new JdbcFineDao(provider), new PerDayFineStrategy(),
                ClockProvider.system(), new AuditService(new JdbcAuditDao()),
                NotificationCenter.shared());
    }

    /**
     * Stores a flash message for the next GET.
     *
     * @param request current request
     * @param message message to show
     */
    static void flash(HttpServletRequest request, String message) {
        request.getSession(true).setAttribute(SESSION_FLASH, message);
    }

    /**
     * Moves the pending flash message into the request attributes.
     *
     * @param request current request
     */
    static void moveFlash(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return;
        }
        Object flash = session.getAttribute(SESSION_FLASH);
        if (flash != null) {
            session.removeAttribute(SESSION_FLASH);
            request.setAttribute(ATTR_FLASH, flash);
        }
    }

    /**
     * Redirects to a context-relative path.
     *
     * @param request  current request
     * @param response current response
     * @param path     context-relative target
     * @throws IOException when the redirect fails
     */
    static void redirect(HttpServletRequest request, HttpServletResponse response, String path)
            throws IOException {
        response.sendRedirect(response.encodeRedirectURL(request.getContextPath() + path));
    }

    /**
     * Trims a parameter, returning {@code null} for blank values.
     *
     * @param value raw parameter
     * @return trimmed value or {@code null}
     */
    static String text(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * Parses a 1-based page parameter.
     *
     * @param rawPage raw parameter
     * @return page number, never below one
     */
    static int parsePage(String rawPage) {
        if (rawPage == null || rawPage.isBlank()) {
            return FIRST_PAGE;
        }
        try {
            return Math.max(Integer.parseInt(rawPage.trim()), FIRST_PAGE);
        } catch (NumberFormatException e) {
            return FIRST_PAGE;
        }
    }

    /**
     * Computes the number of pages.
     *
     * @param total total rows
     * @param size  page size
     * @return page count, at least one
     */
    static int totalPages(long total, int size) {
        if (total <= 0 || size <= 0) {
            return FIRST_PAGE;
        }
        return (int) Math.max(1L, (total + size - 1L) / size);
    }

    /**
     * Status options for the filter select.
     *
     * @return all loan statuses with Vietnamese labels
     */
    static List<OptionRef> statusOptions() {
        List<OptionRef> options = new ArrayList<>();
        for (LoanStatus status : LoanStatus.values()) {
            options.add(new OptionRef(status.name(), status.label()));
        }
        return options;
    }

    /**
     * Reads the authenticated user from the session.
     *
     * @param request current request
     * @return session user, or {@code null}
     */
    static SessionUser currentUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(SessionKeys.USER);
        return value instanceof SessionUser ? (SessionUser) value : null;
    }
}
