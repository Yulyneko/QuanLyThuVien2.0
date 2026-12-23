package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.FineSummary;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.DeskService;
import quanlythuvien.service.LibraryException;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Service desk screen: the librarian enters the reader's persistent
 * 8-character code, sees the reader account with pending reservations and
 * active loans, then confirms a handover or receives a return.
 */
public class CheckoutServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(CheckoutServlet.class);

    static final String VIEW = "/WEB-INF/views/loan/checkout.jsp";
    static final String DESK_PATH = "/librarian/loans/checkout";
    static final String SESSION_CODE = "deskCode";

    private static final String PARAM_ACTION = "action";
    private static final String ACTION_LOOKUP = "lookup";
    private static final String ACTION_HANDOVER = "handover";
    private static final String ACTION_RETURN = "return";
    private static final String ACTION_BORROW = "borrow";
    private static final String PARAM_CODE = "code";
    private static final String PARAM_COPY_ID = "copyId";
    private static final String PARAM_RESERVATION_ID = "reservationId";
    private static final String PARAM_LOAN_ID = "loanId";
    private static final String PARAM_DAMAGE_LEVEL = "damageLevel";
    private static final String DAMAGE_NONE = "NONE";
    private static final String ATTR_CODE = "code";
    private static final String ATTR_DESK = "desk";

    /**
     * Desk service for this request; tests override it.
     *
     * @return production desk service
     */
    protected DeskService deskService() {
        return LoanWeb.deskService();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        LoanWeb.moveFlash(request);
        String code = sessionCode(request);
        if (code != null) {
            try {
                showDesk(request, code);
            } catch (LibraryException e) {
                clearSessionCode(request);
                request.setAttribute(LoanWeb.ATTR_ERROR, e.getMessage());
            }
        }
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String action = LoanWeb.text(request.getParameter(PARAM_ACTION));
        try {
            if (action == null || ACTION_LOOKUP.equals(action)) {
                lookup(request, response);
            } else if (ACTION_HANDOVER.equals(action)) {
                handover(request, response);
            } else if (ACTION_RETURN.equals(action)) {
                receiveReturn(request, response);
            } else if (ACTION_BORROW.equals(action)) {
                borrow(request, response);
            } else {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            }
        } catch (DataAccessException e) {
            log.error("Desk operation failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void lookup(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String code = LoanWeb.text(request.getParameter(PARAM_CODE));
        try {
            showDesk(request, code);
            request.getSession(true).setAttribute(SESSION_CODE, code);
        } catch (LibraryException e) {
            log.warn("Reader code lookup rejected: {}", e.getMessage());
            clearSessionCode(request);
            request.setAttribute(LoanWeb.ATTR_ERROR, e.getMessage());
            request.setAttribute(ATTR_CODE, code);
        }
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    private void handover(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        String code = sessionCode(request);
        String[] rawIds = request.getParameterValues(PARAM_RESERVATION_ID);
        List<String> reservationIds = rawIds == null ? List.of() : Arrays.asList(rawIds);
        try {
            List<String> loanIds = deskService().handoverReserved(code, reservationIds,
                    actorId(request));
            LoanWeb.flash(request, "Đã tạo phiếu mượn: " + String.join(", ", loanIds));
            LoanWeb.redirect(request, response, DESK_PATH);
        } catch (LibraryException e) {
            rejectDesk(request, response, code, e);
        }
    }

    private void borrow(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        String code = sessionCode(request);
        String copyId = LoanWeb.text(request.getParameter(PARAM_COPY_ID));
        try {
            String loanId = deskService().borrowAtDesk(code, copyId, actorId(request));
            LoanWeb.flash(request, "Đã tạo phiếu mượn: " + loanId);
            LoanWeb.redirect(request, response, DESK_PATH);
        } catch (LibraryException e) {
            rejectDesk(request, response, code, e);
        }
    }

    private void receiveReturn(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        String code = sessionCode(request);
        String loanId = LoanWeb.text(request.getParameter(PARAM_LOAN_ID));
        try {
            DamageLevel damage = parseDamage(request.getParameter(PARAM_DAMAGE_LEVEL));
            List<FineSummary> fines = deskService().returnAtDesk(code, loanId, damage,
                    actorId(request));
            String message = "Đã nhận trả phiếu " + loanId;
            if (!fines.isEmpty()) {
                message += " (" + fines.size() + " khoản phạt)";
            }
            LoanWeb.flash(request, message);
            LoanWeb.redirect(request, response, DESK_PATH);
        } catch (LibraryException e) {
            rejectDesk(request, response, code, e);
        }
    }

    private void showDesk(HttpServletRequest request, String code) {
        request.setAttribute(ATTR_CODE, code);
        request.setAttribute(ATTR_DESK, deskService().deskLookup(code));
    }

    private void rejectDesk(HttpServletRequest request, HttpServletResponse response,
                            String code, LibraryException failure)
            throws ServletException, IOException {
        log.warn("Desk action rejected: {}", failure.getMessage(), failure.getCause());
        request.setAttribute(LoanWeb.ATTR_ERROR, failure.getMessage());
        if (code != null) {
            try {
                showDesk(request, code);
            } catch (LibraryException lookupFailure) {
                log.debug("Desk code no longer resolves: {}", lookupFailure.getMessage());
                clearSessionCode(request);
            }
        }
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    private static DamageLevel parseDamage(String raw) {
        String value = LoanWeb.text(raw);
        if (value == null || DAMAGE_NONE.equalsIgnoreCase(value)) {
            return null;
        }
        try {
            return DamageLevel.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new LibraryException("Tình trạng sách không hợp lệ", e);
        }
    }

    private static String sessionCode(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(SESSION_CODE);
        return value instanceof String ? (String) value : null;
    }

    private static void clearSessionCode(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.removeAttribute(SESSION_CODE);
        }
    }

    private static String actorId(HttpServletRequest request) {
        SessionUser user = LoanWeb.currentUser(request);
        return user == null ? "unknown" : user.getPersonId();
    }
}
