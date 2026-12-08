package quanlythuvien.web.servlet;

import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.dao.JdbcReservationDao;
import quanlythuvien.model.OptionRef;
import quanlythuvien.model.ReservationStatus;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.ClockProvider;
import quanlythuvien.service.ReservationService;
import quanlythuvien.util.DatabaseConnection;
import quanlythuvien.web.SessionKeys;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Shared wiring, flash messages and pagination for the reservation servlet.
 */
final class ReservationWeb {

    static final String SESSION_FLASH = "reservationFlash";
    static final String SESSION_ERROR = "reservationError";
    static final String ATTR_FLASH = "flashMessage";
    static final String ATTR_ERROR = "errorMessage";
    static final int FIRST_PAGE = 1;

    private ReservationWeb() {
    }

    /**
     * Builds a reservation service backed by the pooled database.
     *
     * @return production service
     */
    static ReservationService service() {
        ConnectionProvider provider = () -> DatabaseConnection.getInstance().getConnection();
        return new ReservationService(new JdbcReservationDao(provider), ClockProvider.system());
    }

    /**
     * Stores a success flash for the next GET.
     *
     * @param request current request
     * @param message message to show
     */
    static void flash(HttpServletRequest request, String message) {
        request.getSession(true).setAttribute(SESSION_FLASH, message);
    }

    /**
     * Stores an error flash for the next GET.
     *
     * @param request current request
     * @param message message to show
     */
    static void flashError(HttpServletRequest request, String message) {
        request.getSession(true).setAttribute(SESSION_ERROR, message);
    }

    /**
     * Moves pending flash messages into request attributes.
     *
     * @param request current request
     */
    static void moveFlash(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return;
        }
        move(session, request, SESSION_FLASH, ATTR_FLASH);
        move(session, request, SESSION_ERROR, ATTR_ERROR);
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
     * Parses an optional status filter.
     *
     * @param rawStatus raw parameter
     * @return the status, or {@code null} for "all" and invalid values
     */
    static ReservationStatus parseStatus(String rawStatus) {
        String value = text(rawStatus);
        if (value == null) {
            return null;
        }
        try {
            return ReservationStatus.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Status options for the filter select.
     *
     * @return all reservation statuses with Vietnamese labels
     */
    static List<OptionRef> statusOptions() {
        List<OptionRef> options = new ArrayList<>();
        for (ReservationStatus status : ReservationStatus.values()) {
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

    private static void move(HttpSession session, HttpServletRequest request,
                             String sessionKey, String requestKey) {
        Object value = session.getAttribute(sessionKey);
        if (value != null) {
            session.removeAttribute(sessionKey);
            request.setAttribute(requestKey, value);
        }
    }
}
