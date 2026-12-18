package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.model.FineSummary;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.LoanSummary;
import quanlythuvien.model.Page;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.LibraryException;
import quanlythuvien.service.LoanService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Loan lists: the librarian view at {@code /librarian/loans} with a status
 * filter and pagination, and the reader's own active loans at
 * {@code /reader/loans}.
 */
public class LoanServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(LoanServlet.class);

    static final String VIEW = "/WEB-INF/views/loan/list.jsp";
    static final String DETAIL_VIEW = "/WEB-INF/views/loan/detail.jsp";
    static final String LIBRARIAN_PATH = "/librarian/loans";
    static final String READER_PATH = "/reader/loans";
    static final String LIBRARIAN_DETAIL_PATH = "/librarian/loans/detail";
    static final String READER_DETAIL_PATH = "/reader/loans/detail";

    private static final String PARAM_PAGE = "page";
    private static final String PARAM_STATUS = "status";
    private static final String PARAM_LOAN_ID = "loanId";
    private static final String PARAM_ACTION = "action";
    private static final String ACTION_RENEW = "renew";

    /**
     * Loan service for this request; tests override it.
     *
     * @return production service
     */
    protected LoanService loanService() {
        return LoanWeb.service();
    }

    /**
     * Looks up one loan for the detail page; tests override it.
     *
     * @param loanId loan primary key
     * @return loan summary when it exists
     */
    protected Optional<LoanSummary> findLoan(String loanId) {
        return loanService().find(loanId);
    }

    /**
     * Lists the fines of one loan for the detail page; tests override it.
     *
     * @param loanId loan primary key
     * @return fines assessed for the loan
     */
    protected List<FineSummary> finesForLoan(String loanId) {
        return loanService().finesForLoan(loanId);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String path = request.getServletPath();
        boolean reader = READER_PATH.equals(path);
        if (!reader && !LIBRARIAN_PATH.equals(path)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        SessionUser user = LoanWeb.currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!ACTION_RENEW.equals(LoanWeb.text(request.getParameter(PARAM_ACTION)))) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        String loanId = LoanWeb.text(request.getParameter(PARAM_LOAN_ID));
        try {
            loanService().renew(loanId, user.getPersonId());
            LoanWeb.flash(request, "Đã gia hạn phiếu " + loanId);
        } catch (LibraryException e) {
            log.warn("Renewal rejected: {}", e.getMessage(), e.getCause());
            LoanWeb.flash(request, "Không thể gia hạn: " + e.getMessage());
        } catch (DataAccessException e) {
            log.error("Renewal failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }
        LoanWeb.redirect(request, response, reader ? READER_PATH : LIBRARIAN_PATH);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String path = request.getServletPath();
        if (LIBRARIAN_DETAIL_PATH.equals(path) || READER_DETAIL_PATH.equals(path)) {
            renderDetail(request, response, READER_DETAIL_PATH.equals(path));
            return;
        }
        if (READER_PATH.equals(path)) {
            renderReader(request, response);
            return;
        }
        renderLibrarian(request, response);
    }

    private void renderDetail(HttpServletRequest request, HttpServletResponse response,
                              boolean readerView) throws ServletException, IOException {
        SessionUser user = LoanWeb.currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String loanId = LoanWeb.text(request.getParameter(PARAM_LOAN_ID));
        if (loanId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        try {
            LoanSummary loan = findLoan(loanId).orElse(null);
            if (loan == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            if (readerView && !user.getPersonId().equals(loan.readerId())) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            request.setAttribute("loan", loan);
            request.setAttribute("fines", finesForLoan(loanId));
            request.setAttribute("readerView", readerView);
            LoanWeb.moveFlash(request);
            request.getRequestDispatcher(DETAIL_VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Loan detail failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void renderLibrarian(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        LoanStatus status = parseStatus(request.getParameter(PARAM_STATUS));
        int pageNumber = LoanWeb.parsePage(request.getParameter(PARAM_PAGE));
        try {
            Page<LoanSummary> loans = loanService().page(status, pageNumber,
                    LoanService.DEFAULT_PAGE_SIZE);
            int totalPages = LoanWeb.totalPages(loans.total(), loans.size());
            if (loans.page() > totalPages) {
                loans = loanService().page(status, totalPages, LoanService.DEFAULT_PAGE_SIZE);
            }
            request.setAttribute("loans", loans);
            request.setAttribute("statuses", LoanWeb.statusOptions());
            request.setAttribute("selectedStatus", status == null ? "" : status.name());
            request.setAttribute("pageNumber", loans.page());
            request.setAttribute("totalPages", totalPages);
            request.setAttribute("readerView", Boolean.FALSE);
            LoanWeb.moveFlash(request);
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Loan list failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void renderReader(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = LoanWeb.currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        try {
            request.setAttribute("loans", loanService().activeLoans(user.getPersonId()));
            request.setAttribute("readerView", Boolean.TRUE);
            LoanWeb.moveFlash(request);
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Reader loan list failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private static LoanStatus parseStatus(String rawStatus) {
        String value = LoanWeb.text(rawStatus);
        if (value == null) {
            return null;
        }
        try {
            return LoanStatus.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            log.debug("Ignoring invalid loan status '{}'", rawStatus);
            return null;
        }
    }
}
