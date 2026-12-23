package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.model.FineFilter;
import quanlythuvien.model.FineSummary;
import quanlythuvien.model.FineTotals;
import quanlythuvien.model.FineType;
import quanlythuvien.model.OptionRef;
import quanlythuvien.model.Page;
import quanlythuvien.model.Role;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.FineService;
import quanlythuvien.service.LibraryException;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Fine screens: the librarian list and collection at {@code /librarian/fines},
 * the admin waiver at {@code /admin/fines/waive} and the reader's own fines at
 * {@code /reader/fines}.
 * <p>
 * Reader identity always comes from the session. The waiver route is guarded
 * twice: the role filter blocks other roles and the service re-reads the role
 * from the database before writing the audit row.
 * </p>
 */
public class FineServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(FineServlet.class);

    static final String VIEW = "/WEB-INF/views/fine/list.jsp";
    static final String DETAIL_VIEW = "/WEB-INF/views/fine/detail.jsp";
    static final String LIBRARIAN_PATH = "/librarian/fines";
    static final String LIBRARIAN_DETAIL_PATH = "/librarian/fines/detail";
    static final String ADMIN_WAIVE_PATH = "/admin/fines/waive";
    static final String READER_PATH = "/reader/fines";
    static final String READER_DETAIL_PATH = "/reader/fines/detail";

    private static final String PARAM_PAGE = "page";
    private static final String PARAM_PAID = "paid";
    private static final String PARAM_TYPE = "type";
    private static final String PARAM_FINE_ID = "fineId";
    private static final String PARAM_REASON = "reason";

    private static final String PAID_VALUE = "paid";
    private static final String UNPAID_VALUE = "unpaid";

    /**
     * Fine service for this request; tests override it.
     *
     * @return production service
     */
    protected FineService fineService() {
        return LoanWeb.fineService();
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
        if (LIBRARIAN_PATH.equals(path)) {
            renderLibrarian(request, response);
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String path = request.getServletPath();
        if (ADMIN_WAIVE_PATH.equals(path)) {
            waive(request, response);
            return;
        }
        if (LIBRARIAN_PATH.equals(path)) {
            pay(request, response);
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void renderDetail(HttpServletRequest request, HttpServletResponse response,
                              boolean readerView) throws ServletException, IOException {
        SessionUser user = LoanWeb.currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String fineId = LoanWeb.text(request.getParameter(PARAM_FINE_ID));
        if (fineId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        try {
            FineSummary fine = fineService().find(fineId).orElse(null);
            if (fine == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            if (readerView && !user.getPersonId().equals(fine.getReaderId())) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            request.setAttribute("fine", fine);
            request.setAttribute("readerView", readerView);
            LoanWeb.moveFlash(request);
            request.getRequestDispatcher(DETAIL_VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Fine detail failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void renderLibrarian(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        FineFilter filter = filter(request);
        int pageNumber = LoanWeb.parsePage(request.getParameter(PARAM_PAGE));
        try {
            Page<FineSummary> fines = fineService().page(filter, pageNumber,
                    FineService.DEFAULT_PAGE_SIZE);
            int totalPages = LoanWeb.totalPages(fines.total(), fines.size());
            if (fines.page() > totalPages) {
                fines = fineService().page(filter, totalPages, FineService.DEFAULT_PAGE_SIZE);
            }
            request.setAttribute("fines", fines);
            request.setAttribute("pageNumber", fines.page());
            request.setAttribute("totalPages", totalPages);
            request.setAttribute("types", typeOptions());
            request.setAttribute("selectedType", filter.type() == null ? "" : filter.type().name());
            request.setAttribute("selectedPaid", paidValue(filter.paid()));
            request.setAttribute("adminView", isAdmin(request));
            request.setAttribute("readerView", Boolean.FALSE);
            LoanWeb.moveFlash(request);
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Fine list failed", e);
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
            List<FineSummary> fines = fineService().byReader(user.getPersonId());
            request.setAttribute("fines", fines);
            request.setAttribute("totals", FineTotals.of(fines));
            request.setAttribute("readerView", Boolean.TRUE);
            request.setAttribute("adminView", Boolean.FALSE);
            LoanWeb.moveFlash(request);
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Reader fine list failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void pay(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = LoanWeb.currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String fineId = LoanWeb.text(request.getParameter(PARAM_FINE_ID));
        try {
            fineService().pay(fineId, user.getPersonId());
            LoanWeb.flash(request, "Đã thu phạt phiếu " + fineId);
        } catch (LibraryException e) {
            log.warn("Fine collection rejected: {}", e.getMessage(), e.getCause());
            LoanWeb.flash(request, "Không thể thu phạt: " + e.getMessage());
        } catch (DataAccessException e) {
            log.error("Fine collection failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }
        LoanWeb.redirect(request, response, LIBRARIAN_PATH);
    }

    private void waive(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = LoanWeb.currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String fineId = LoanWeb.text(request.getParameter(PARAM_FINE_ID));
        String reason = LoanWeb.text(request.getParameter(PARAM_REASON));
        try {
            fineService().waive(fineId, reason, user.getPersonId());
            LoanWeb.flash(request, "Đã miễn phạt phiếu " + fineId);
        } catch (LibraryException e) {
            log.warn("Fine waiver rejected: {}", e.getMessage(), e.getCause());
            LoanWeb.flash(request, "Không thể miễn phạt: " + e.getMessage());
        } catch (DataAccessException e) {
            log.error("Fine waiver failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }
        LoanWeb.redirect(request, response, LIBRARIAN_PATH);
    }

    private static boolean isAdmin(HttpServletRequest request) {
        SessionUser user = LoanWeb.currentUser(request);
        return user != null && user.getRole() == Role.ADMIN;
    }

    private static FineFilter filter(HttpServletRequest request) {
        Boolean paid = null;
        String rawPaid = LoanWeb.text(request.getParameter(PARAM_PAID));
        if (PAID_VALUE.equals(rawPaid)) {
            paid = Boolean.TRUE;
        } else if (UNPAID_VALUE.equals(rawPaid)) {
            paid = Boolean.FALSE;
        }
        return new FineFilter(paid, parseType(request.getParameter(PARAM_TYPE)), null);
    }

    private static String paidValue(Boolean paid) {
        if (paid == null) {
            return "";
        }
        return paid ? PAID_VALUE : UNPAID_VALUE;
    }

    private static FineType parseType(String rawType) {
        String value = LoanWeb.text(rawType);
        if (value == null) {
            return null;
        }
        try {
            return FineType.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            log.debug("Ignoring invalid fine type '{}'", rawType);
            return null;
        }
    }

    private static List<OptionRef> typeOptions() {
        List<OptionRef> options = new ArrayList<>();
        for (FineType type : FineType.values()) {
            options.add(new OptionRef(type.name(), type.label()));
        }
        return options;
    }
}
