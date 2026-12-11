package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.JdbcCopyDao;
import quanlythuvien.dao.JdbcDocumentDao;
import quanlythuvien.dao.JdbcPurchaseOrderDao;
import quanlythuvien.dao.JdbcSupplierDao;
import quanlythuvien.dao.PurchaseOrderDao;
import quanlythuvien.dao.SupplierDao;
import quanlythuvien.model.Document;
import quanlythuvien.model.Page;
import quanlythuvien.model.PurchaseOrder;
import quanlythuvien.model.PurchaseState;
import quanlythuvien.model.Role;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.CatalogService;
import quanlythuvien.service.ClockProvider;
import quanlythuvien.service.LibraryException;
import quanlythuvien.service.ProcurementService;
import quanlythuvien.util.DatabaseConnection;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Purchase screens: the librarian list, draft form and detail at
 * {@code /librarian/purchases}, and the admin list with approval at
 * {@code /admin/purchases}.
 * <p>
 * Every write is a POST protected by the CSRF filter and ends with a redirect
 * to the detail page, so a refresh never repeats the action.
 * </p>
 */
public class PurchaseServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(PurchaseServlet.class);

    static final String LIBRARIAN_PATH = "/librarian/purchases";
    static final String FORM_PATH = "/librarian/purchases/form";
    static final String DETAIL_PATH = "/librarian/purchases/detail";
    static final String ADMIN_PATH = "/admin/purchases";

    static final String LIST_VIEW = "/WEB-INF/views/purchase/list.jsp";
    static final String FORM_VIEW = "/WEB-INF/views/purchase/form.jsp";
    static final String DETAIL_VIEW = "/WEB-INF/views/purchase/detail.jsp";

    private static final String PARAM_PAGE = "page";
    private static final String PARAM_STATUS = "status";
    private static final String PARAM_ID = "id";
    private static final String PARAM_ACTION = "action";
    private static final String PARAM_SUPPLIER = "supplierId";
    private static final String PARAM_REASON = "reason";

    private static final String ACTION_SUBMIT = "submit";
    private static final String ACTION_APPROVE = "approve";
    private static final String ACTION_RECEIVE = "receive";
    private static final String ACTION_CANCEL = "cancel";

    private static final String ATTR_ORDERS = "orders";
    private static final String ATTR_ORDER = "order";
    private static final String ATTR_STATES = "states";
    private static final String ATTR_SELECTED_STATUS = "selectedStatus";
    private static final String ATTR_LIST_PATH = "listPath";
    private static final String ATTR_ADMIN_VIEW = "adminView";
    private static final String ATTR_SUPPLIERS = "suppliers";
    private static final String ATTR_DOCUMENTS = "documents";
    private static final String ATTR_ROW_COUNT = "rowCount";

    private static final int FORM_ROWS = 5;
    private static final String INVALID_ACTION = "Thao tác không hợp lệ";

    /**
     * Purchase service for this request; tests override it.
     *
     * @return production service
     */
    protected ProcurementService procurementService() {
        ConnectionProvider provider = provider();
        return new ProcurementService(new JdbcPurchaseOrderDao(provider),
                new JdbcCopyDao(provider), ClockProvider.system());
    }

    /**
     * Supplier reader for this request; tests override it.
     *
     * @return production DAO
     */
    protected SupplierDao supplierDao() {
        return new JdbcSupplierDao(provider());
    }

    /**
     * Catalog reader used by the draft form; tests override it.
     *
     * @return production service
     */
    protected CatalogService catalogService() {
        return new CatalogService(new JdbcDocumentDao(provider()));
    }

    private static ConnectionProvider provider() {
        return () -> DatabaseConnection.getInstance().getConnection();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String path = request.getServletPath();
        if (LIBRARIAN_PATH.equals(path) || ADMIN_PATH.equals(path)) {
            renderList(request, response, ADMIN_PATH.equals(path));
            return;
        }
        if (FORM_PATH.equals(path)) {
            renderForm(request, response);
            return;
        }
        if (DETAIL_PATH.equals(path)) {
            renderDetail(request, response);
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = LoanWeb.currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String path = request.getServletPath();
        if (FORM_PATH.equals(path)) {
            createDraft(request, response, user);
            return;
        }
        if (ADMIN_PATH.equals(path)) {
            approve(request, response, user);
            return;
        }
        if (LIBRARIAN_PATH.equals(path)) {
            handleLibrarianAction(request, response, user);
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void renderList(HttpServletRequest request, HttpServletResponse response, boolean adminView)
            throws ServletException, IOException {
        PurchaseState status = PurchaseWeb.parseStatus(request.getParameter(PARAM_STATUS));
        int pageNumber = LoanWeb.parsePage(request.getParameter(PARAM_PAGE));
        try {
            ProcurementService service = procurementService();
            Page<PurchaseOrder> orders = service.page(status, pageNumber,
                    ProcurementService.DEFAULT_PAGE_SIZE);
            int totalPages = LoanWeb.totalPages(orders.total(), orders.size());
            if (orders.page() > totalPages) {
                orders = service.page(status, totalPages,
                        ProcurementService.DEFAULT_PAGE_SIZE);
            }
            request.setAttribute(ATTR_ORDERS, orders);
            request.setAttribute("pageNumber", orders.page());
            request.setAttribute("totalPages", totalPages);
            request.setAttribute(ATTR_STATES, PurchaseWeb.stateOptions());
            request.setAttribute(ATTR_SELECTED_STATUS, status == null ? "" : status.name());
            request.setAttribute(ATTR_LIST_PATH, adminView ? ADMIN_PATH : LIBRARIAN_PATH);
            request.setAttribute(ATTR_ADMIN_VIEW, adminView);
            LoanWeb.moveFlash(request);
            request.getRequestDispatcher(LIST_VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Purchase list failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void renderForm(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            request.setAttribute(ATTR_SUPPLIERS, supplierDao().options());
            request.setAttribute(ATTR_DOCUMENTS, documentOptions());
            request.setAttribute(ATTR_ROW_COUNT, FORM_ROWS);
            LoanWeb.moveFlash(request);
            request.getRequestDispatcher(FORM_VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Purchase form failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void renderDetail(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String orderId = LoanWeb.text(request.getParameter(PARAM_ID));
        if (orderId == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try {
            PurchaseOrder order = procurementService().find(orderId).orElse(null);
            if (order == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            SessionUser user = LoanWeb.currentUser(request);
            request.setAttribute(ATTR_ORDER, order);
            request.setAttribute(ATTR_ADMIN_VIEW,
                    user != null && Role.ADMIN == user.getRole());
            LoanWeb.moveFlash(request);
            request.getRequestDispatcher(DETAIL_VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Purchase detail failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void createDraft(HttpServletRequest request, HttpServletResponse response, SessionUser user)
            throws IOException {
        String supplierId = LoanWeb.text(request.getParameter(PARAM_SUPPLIER));
        List<PurchaseOrderDao.Item> items;
        try {
            items = PurchaseWeb.readItems(request);
        } catch (LibraryException e) {
            log.warn("Purchase draft rejected: {}", e.getMessage());
            LoanWeb.flash(request, "Không thể tạo đơn mua: " + e.getMessage());
            LoanWeb.redirect(request, response, FORM_PATH);
            return;
        }
        try {
            String orderId = procurementService().createDraft(supplierId, items, user.getPersonId());
            LoanWeb.flash(request, "Đã tạo đơn mua " + orderId);
            LoanWeb.redirect(request, response, DETAIL_PATH + "?id=" + encodeId(orderId));
        } catch (LibraryException e) {
            log.warn("Purchase draft rejected: {}", e.getMessage());
            LoanWeb.flash(request, "Không thể tạo đơn mua: " + e.getMessage());
            LoanWeb.redirect(request, response, FORM_PATH);
        } catch (DataAccessException e) {
            log.error("Purchase draft failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void approve(HttpServletRequest request, HttpServletResponse response, SessionUser user)
            throws IOException {
        String orderId = LoanWeb.text(request.getParameter(PARAM_ID));
        if (orderId == null || !ACTION_APPROVE.equals(LoanWeb.text(request.getParameter(PARAM_ACTION)))) {
            LoanWeb.flash(request, INVALID_ACTION);
            LoanWeb.redirect(request, response, ADMIN_PATH);
            return;
        }
        applyAndRedirect(request, response, orderId,
                () -> procurementService().approve(orderId, user.getPersonId()),
                "Đã duyệt đơn mua " + orderId);
    }

    private void handleLibrarianAction(HttpServletRequest request, HttpServletResponse response,
                                       SessionUser user) throws IOException {
        String orderId = LoanWeb.text(request.getParameter(PARAM_ID));
        String action = LoanWeb.text(request.getParameter(PARAM_ACTION));
        if (orderId == null || action == null) {
            LoanWeb.flash(request, INVALID_ACTION);
            LoanWeb.redirect(request, response, LIBRARIAN_PATH);
            return;
        }
        Runnable operation = operationFor(request, action, orderId, user);
        if (operation == null) {
            LoanWeb.flash(request, INVALID_ACTION);
            LoanWeb.redirect(request, response, LIBRARIAN_PATH);
            return;
        }
        applyAndRedirect(request, response, orderId, operation, PurchaseWeb.flashFor(action, orderId));
    }

    private Runnable operationFor(HttpServletRequest request, String action, String orderId,
                                  SessionUser user) {
        ProcurementService service = procurementService();
        String reason = request.getParameter(PARAM_REASON);
        return switch (action) {
            case ACTION_SUBMIT -> () -> service.submit(orderId, user.getPersonId());
            case ACTION_RECEIVE -> () -> service.receive(orderId, user.getPersonId());
            case ACTION_CANCEL -> () -> service.cancel(orderId, reason, user.getPersonId());
            default -> null;
        };
    }

    private void applyAndRedirect(HttpServletRequest request, HttpServletResponse response,
                                  String orderId, Runnable operation,
                                  String successMessage) throws IOException {
        try {
            operation.run();
            LoanWeb.flash(request, successMessage);
        } catch (LibraryException e) {
            log.warn("Purchase action rejected: {}", e.getMessage());
            LoanWeb.flash(request, "Không thể thực hiện: " + e.getMessage());
        } catch (DataAccessException e) {
            log.error("Purchase action failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }
        LoanWeb.redirect(request, response, DETAIL_PATH + "?id=" + encodeId(orderId));
    }

    private static String encodeId(String orderId) {
        return URLEncoder.encode(orderId, StandardCharsets.UTF_8);
    }

    private List<Document> documentOptions() {
        return catalogService().page(null, null, 1, CatalogService.MAX_PAGE_SIZE).items();
    }
}
