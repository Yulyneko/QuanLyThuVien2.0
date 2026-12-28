package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.JdbcBudgetDao;
import quanlythuvien.error.LibraryException;
import quanlythuvien.model.Budget;
import quanlythuvien.service.BudgetService;
import quanlythuvien.util.DatabaseConnection;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Admin budget management: list, create a yearly budget and change its limit
 * at {@code /admin/budgets}.
 * <p>
 * The path sits below {@code /admin}, so {@code RoleFilter} already limits
 * access to ADMIN. Writes are POST requests protected by the CSRF filter and
 * redirect to the list with a flash message.
 * </p>
 */
public class BudgetServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(BudgetServlet.class);

    static final String LIST_PATH = "/admin/budgets";
    static final String VIEW_LIST = "/WEB-INF/views/budget/list.jsp";
    static final String VIEW_FORM = "/WEB-INF/views/budget/form.jsp";

    static final String PATH_FORM = "/form";

    private static final String PARAM_ID = "id";
    private static final String PARAM_YEAR = "fiscalYear";
    private static final String PARAM_TOTAL = "totalAmount";

    private static final String ATTR_BUDGETS = "budgets";
    private static final String ATTR_EDIT_ID = "editId";
    private static final String ATTR_YEAR = "fiscalYear";
    private static final String ATTR_TOTAL = "totalAmount";
    private static final String ATTR_FLASH = "flashMessage";
    private static final String ATTR_ERROR = "errorMessage";

    private static final String SESSION_FLASH = "budgetFlash";

    /**
     * Budget service for this request; tests override it.
     *
     * @return production service
     */
    protected BudgetService budgetService() {
        ConnectionProvider provider = () -> DatabaseConnection.getInstance().getConnection();
        return new BudgetService(new JdbcBudgetDao(provider));
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String path = request.getPathInfo();
        if (path == null || path.isEmpty() || "/".equals(path)) {
            renderList(request, response);
            return;
        }
        if (PATH_FORM.equals(path)) {
            renderForm(request, response);
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String path = request.getPathInfo();
        if (path == null || path.isEmpty() || "/".equals(path)) {
            handleSave(request, response);
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void renderList(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            List<Budget> budgets = budgetService().findAll();
            request.setAttribute(ATTR_BUDGETS, budgets);
            moveFlash(request);
            request.getRequestDispatcher(VIEW_LIST).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Budget list failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void renderForm(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String editId = optionalText(request.getParameter(PARAM_ID));
        request.setAttribute(ATTR_EDIT_ID, "");
        request.setAttribute(ATTR_YEAR, "");
        request.setAttribute(ATTR_TOTAL, "");
        if (editId != null) {
            try {
                Optional<Budget> found = budgetService().findById(editId);
                if (found.isPresent()) {
                    Budget budget = found.get();
                    request.setAttribute(ATTR_EDIT_ID, budget.id());
                    request.setAttribute(ATTR_YEAR, String.valueOf(budget.fiscalYear()));
                    request.setAttribute(ATTR_TOTAL, budget.totalAmount().toPlainString());
                } else {
                    request.setAttribute(ATTR_ERROR, "Không tìm thấy ngân sách " + editId);
                }
            } catch (DataAccessException e) {
                log.error("Budget form failed for id {}", editId, e);
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                return;
            }
        }
        moveFlash(request);
        request.getRequestDispatcher(VIEW_FORM).forward(request, response);
    }

    private void handleSave(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String editId = optionalText(request.getParameter(PARAM_ID));
        String rawYear = optionalText(request.getParameter(PARAM_YEAR));
        String rawTotal = optionalText(request.getParameter(PARAM_TOTAL));
        try {
            BigDecimal total = parseAmount(rawTotal);
            String message;
            if (editId == null) {
                int year = parseYear(rawYear);
                String id = budgetService().create(year, total);
                message = "Đã thêm ngân sách năm " + year + " (" + id + ")";
            } else {
                budgetService().updateTotal(editId, total);
                message = "Đã cập nhật ngân sách " + editId;
            }
            request.getSession(true).setAttribute(SESSION_FLASH, message);
            redirectToList(request, response);
        } catch (LibraryException e) {
            log.warn("Saving budget rejected: {}", e.getMessage(), e.getCause());
            request.setAttribute(ATTR_ERROR, e.getMessage());
            request.setAttribute(ATTR_EDIT_ID, editId == null ? "" : editId);
            request.setAttribute(ATTR_YEAR, rawYear == null ? "" : rawYear);
            request.setAttribute(ATTR_TOTAL, rawTotal == null ? "" : rawTotal);
            request.getRequestDispatcher(VIEW_FORM).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Saving budget failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private static int parseYear(String rawYear) {
        if (rawYear == null) {
            throw new LibraryException("Năm ngân sách không được để trống");
        }
        try {
            return Integer.parseInt(rawYear);
        } catch (NumberFormatException e) {
            throw new LibraryException("Năm ngân sách không hợp lệ", e);
        }
    }

    private static BigDecimal parseAmount(String rawTotal) {
        if (rawTotal == null) {
            throw new LibraryException("Tổng ngân sách không được để trống");
        }
        try {
            return new BigDecimal(rawTotal);
        } catch (NumberFormatException e) {
            throw new LibraryException("Tổng ngân sách không hợp lệ", e);
        }
    }

    private static String optionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static void redirectToList(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        String target = request.getContextPath() + LIST_PATH;
        response.sendRedirect(response.encodeRedirectURL(target));
    }

    private static void moveFlash(HttpServletRequest request) {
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
}
