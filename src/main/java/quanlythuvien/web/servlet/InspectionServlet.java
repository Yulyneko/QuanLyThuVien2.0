package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.FineSummary;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.LoanSummary;
import quanlythuvien.model.Page;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.LibraryException;
import quanlythuvien.service.LoanService;
import quanlythuvien.util.Money;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/**
 * Post-return inspection queue. The inspector records the copy as intact,
 * damaged or lost; {@link LoanService#inspect} closes the loan and
 * {@code FineService} writes the overdue, damage or loss fine in the same
 * transaction.
 */
public class InspectionServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(InspectionServlet.class);

    static final String VIEW = "/WEB-INF/views/loan/inspect.jsp";
    static final String PATH = "/librarian/loans/inspect";

    private static final String PARAM_LOAN_ID = "loanId";
    private static final String PARAM_DAMAGED = "damaged";
    private static final String PARAM_DAMAGE_LEVEL = "damageLevel";
    private static final String PARAM_PAGE = "page";
    private static final String TRUE = "true";
    private static final String NO_DAMAGE = "NONE";

    /**
     * Loan service for this request; tests override it.
     *
     * @return production service
     */
    protected LoanService loanService() {
        return LoanWeb.service();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        renderQueue(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String loanId = LoanWeb.text(request.getParameter(PARAM_LOAN_ID));
        LoanService service = loanService();
        try {
            DamageLevel damageLevel = damageLevel(request);
            service.inspect(loanId, damageLevel, actorId(request));
            LoanWeb.flash(request, message(loanId, damageLevel, service.finesForLoan(loanId)));
            LoanWeb.redirect(request, response, PATH);
        } catch (LibraryException e) {
            log.warn("Inspection rejected: {}", e.getMessage(), e.getCause());
            request.setAttribute(LoanWeb.ATTR_ERROR, e.getMessage());
            renderQueue(request, response);
        } catch (DataAccessException e) {
            log.error("Inspection failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    static String message(String loanId, DamageLevel damageLevel, List<FineSummary> fines) {
        BigDecimal total = fines.stream()
                .map(FineSummary::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        String head;
        if (damageLevel == null) {
            head = "Đã hoàn tất kiểm tra phiếu " + loanId;
        } else if (damageLevel == DamageLevel.LOST) {
            head = "Đã ghi nhận mất bản sao của phiếu " + loanId;
        } else {
            head = "Đã ghi nhận bản sao hỏng cho phiếu " + loanId;
        }
        return total.signum() > 0
                ? head + ", phát sinh phạt " + Money.format(total) + " đ"
                : head + ", không phát sinh phạt";
    }

    private static DamageLevel damageLevel(HttpServletRequest request) {
        String rawLevel = LoanWeb.text(request.getParameter(PARAM_DAMAGE_LEVEL));
        if (rawLevel != null) {
            if (NO_DAMAGE.equalsIgnoreCase(rawLevel)) {
                return null;
            }
            try {
                return DamageLevel.valueOf(rawLevel.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new LibraryException("Mức độ hỏng không hợp lệ", e);
            }
        }
        return TRUE.equals(request.getParameter(PARAM_DAMAGED)) ? DamageLevel.HEAVY : null;
    }

    private void renderQueue(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        int pageNumber = LoanWeb.parsePage(request.getParameter(PARAM_PAGE));
        try {
            Page<LoanSummary> loans = loanService().page(LoanStatus.PENDING_INSPECTION,
                    pageNumber, LoanService.DEFAULT_PAGE_SIZE);
            int totalPages = LoanWeb.totalPages(loans.total(), loans.size());
            if (loans.page() > totalPages) {
                loans = loanService().page(LoanStatus.PENDING_INSPECTION, totalPages,
                        LoanService.DEFAULT_PAGE_SIZE);
            }
            request.setAttribute("loans", loans);
            request.setAttribute("pageNumber", loans.page());
            request.setAttribute("totalPages", totalPages);
            LoanWeb.moveFlash(request);
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Inspection queue failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private static String actorId(HttpServletRequest request) {
        SessionUser user = LoanWeb.currentUser(request);
        return user == null ? "unknown" : user.getPersonId();
    }
}
