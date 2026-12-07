package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.LibraryException;
import quanlythuvien.service.LoanService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Librarian QR checkout: {@code GET} shows the form, {@code POST} performs the
 * checkout. Failures re-render the form with the submitted values and the
 * translated message; success uses POST-redirect-GET with a flash message.
 */
public class CheckoutServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(CheckoutServlet.class);

    static final String VIEW = "/WEB-INF/views/loan/checkout.jsp";
    static final String LIST_PATH = "/librarian/loans";

    private static final String PARAM_READER_ID = "readerId";
    private static final String PARAM_COPY_ID = "copyId";
    private static final String PARAM_TOKEN = "token";
    private static final String ATTR_READER_ID = "readerId";
    private static final String ATTR_COPY_ID = "copyId";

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
        LoanWeb.moveFlash(request);
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String readerId = LoanWeb.text(request.getParameter(PARAM_READER_ID));
        String copyId = LoanWeb.text(request.getParameter(PARAM_COPY_ID));
        String token = LoanWeb.text(request.getParameter(PARAM_TOKEN));
        try {
            String loanId = loanService().checkout(readerId, copyId, token, actorId(request));
            LoanWeb.flash(request, "Đã cho mượn, phiếu " + loanId);
            LoanWeb.redirect(request, response, LIST_PATH);
        } catch (LibraryException e) {
            log.warn("Checkout rejected: {}", e.getMessage(), e.getCause());
            request.setAttribute(LoanWeb.ATTR_ERROR, e.getMessage());
            request.setAttribute(ATTR_READER_ID, readerId);
            request.setAttribute(ATTR_COPY_ID, copyId);
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Checkout failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private static String actorId(HttpServletRequest request) {
        SessionUser user = LoanWeb.currentUser(request);
        return user == null ? "unknown" : user.getPersonId();
    }
}
