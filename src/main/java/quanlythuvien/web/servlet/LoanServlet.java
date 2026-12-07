package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.LoanSummary;
import quanlythuvien.model.Page;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.LoanService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;

/**
 * Loan lists: the librarian view at {@code /librarian/loans} with a status
 * filter and pagination, and the reader's own active loans at
 * {@code /reader/loans}.
 */
public class LoanServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(LoanServlet.class);

    static final String VIEW = "/WEB-INF/views/loan/list.jsp";
    static final String LIBRARIAN_PATH = "/librarian/loans";
    static final String READER_PATH = "/reader/loans";

    private static final String PARAM_PAGE = "page";
    private static final String PARAM_STATUS = "status";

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
        if (READER_PATH.equals(request.getServletPath())) {
            renderReader(request, response);
            return;
        }
        renderLibrarian(request, response);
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
