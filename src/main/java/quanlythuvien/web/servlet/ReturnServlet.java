package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.model.LoanSummary;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.LibraryException;
import quanlythuvien.service.LoanService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;

/**
 * Return requests. Librarians look a loan up at
 * {@code /librarian/loans/return}; readers post their own loan from
 * {@code /reader/loans/return} and ownership is checked against the session
 * user, never a request parameter.
 */
public class ReturnServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(ReturnServlet.class);

    static final String VIEW = "/WEB-INF/views/loan/return.jsp";
    static final String LIBRARIAN_PATH = "/librarian/loans/return";
    static final String LIBRARIAN_LIST = "/librarian/loans";
    static final String READER_PATH = "/reader/loans/return";
    static final String READER_LIST = "/reader/loans";

    private static final String PARAM_LOAN_ID = "loanId";
    private static final String ATTR_LOAN = "loan";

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
        if (isReader(request)) {
            LoanWeb.redirect(request, response, READER_LIST);
            return;
        }
        LoanWeb.moveFlash(request);
        String loanId = LoanWeb.text(request.getParameter(PARAM_LOAN_ID));
        if (loanId != null) {
            loanService().find(loanId).ifPresent(loan -> request.setAttribute(ATTR_LOAN, loan));
        }
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        boolean reader = isReader(request);
        String loanId = LoanWeb.text(request.getParameter(PARAM_LOAN_ID));
        String actorId = actorId(request);
        if (reader && !owns(loanId, actorId)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        try {
            loanService().requestReturn(loanId, actorId);
            LoanWeb.flash(request, "Đã gửi yêu cầu trả phiếu " + loanId);
            LoanWeb.redirect(request, response, reader ? READER_LIST : LIBRARIAN_LIST);
        } catch (LibraryException e) {
            log.warn("Return request rejected: {}", e.getMessage(), e.getCause());
            if (reader) {
                LoanWeb.flash(request, "Không thể gửi trả: " + e.getMessage());
                LoanWeb.redirect(request, response, READER_LIST);
                return;
            }
            request.setAttribute(LoanWeb.ATTR_ERROR, e.getMessage());
            loanService().find(loanId).ifPresent(loan -> request.setAttribute(ATTR_LOAN, loan));
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Return request failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private boolean owns(String loanId, String actorId) {
        if (loanId == null) {
            return false;
        }
        Optional<LoanSummary> loan = loanService().find(loanId);
        return loan.isPresent() && actorId.equals(loan.get().readerId());
    }

    private static String actorId(HttpServletRequest request) {
        SessionUser user = LoanWeb.currentUser(request);
        return user == null ? "unknown" : user.getPersonId();
    }

    private static boolean isReader(HttpServletRequest request) {
        return READER_PATH.equals(request.getServletPath());
    }
}
