package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.JdbcSupplierDao;
import quanlythuvien.error.LibraryException;
import quanlythuvien.model.Supplier;
import quanlythuvien.service.SupplierService;
import quanlythuvien.util.DatabaseConnection;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Supplier management: list, create, edit and delete at
 * {@code /librarian/suppliers}.
 * <p>
 * The path sits below {@code /librarian}, so {@code RoleFilter} already limits
 * access to LIBRARIAN and ADMIN. Every write is a POST protected by the CSRF
 * filter; successful writes redirect to the list with a flash message.
 * </p>
 */
public class SupplierServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(SupplierServlet.class);

    static final String LIST_PATH = "/librarian/suppliers";
    static final String VIEW_LIST = "/WEB-INF/views/supplier/list.jsp";
    static final String VIEW_FORM = "/WEB-INF/views/supplier/form.jsp";

    static final String PATH_FORM = "/form";
    static final String PATH_DELETE = "/delete";

    private static final String PARAM_ID = "id";
    private static final String PARAM_NAME = "name";
    private static final String PARAM_CONTACT = "contact";
    private static final String PARAM_ADDRESS = "address";
    private static final String PARAM_EMAIL = "email";

    private static final String ATTR_SUPPLIERS = "suppliers";
    private static final String ATTR_FORM = "form";
    private static final String ATTR_FLASH = "flashMessage";
    private static final String ATTR_ERROR = "errorMessage";

    private static final String SESSION_FLASH = "supplierFlash";
    private static final String SESSION_ERROR = "supplierError";

    /**
     * Supplier service for this request; tests override it.
     *
     * @return production service
     */
    protected SupplierService supplierService() {
        ConnectionProvider provider = () -> DatabaseConnection.getInstance().getConnection();
        return new SupplierService(new JdbcSupplierDao(provider));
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
        if (PATH_DELETE.equals(path)) {
            handleDelete(request, response);
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void renderList(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            List<Supplier> suppliers = supplierService().findAll();
            request.setAttribute(ATTR_SUPPLIERS, suppliers);
            moveFlash(request);
            request.getRequestDispatcher(VIEW_LIST).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Supplier list failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void renderForm(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String editId = optionalText(request.getParameter(PARAM_ID));
        Supplier form = new Supplier(null, null, null, null, null);
        if (editId != null) {
            try {
                Optional<Supplier> found = supplierService().findById(editId);
                if (found.isPresent()) {
                    form = found.get();
                } else {
                    request.setAttribute(ATTR_ERROR, "Không tìm thấy nhà cung cấp " + editId);
                }
            } catch (DataAccessException e) {
                log.error("Supplier form failed for id {}", editId, e);
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                return;
            }
        }
        request.setAttribute(ATTR_FORM, form);
        moveFlash(request);
        request.getRequestDispatcher(VIEW_FORM).forward(request, response);
    }

    private void handleSave(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Supplier form = readForm(request);
        try {
            String message;
            if (form.id() == null) {
                String id = supplierService().create(form);
                message = "Đã thêm nhà cung cấp " + id;
            } else {
                supplierService().update(form);
                message = "Đã cập nhật nhà cung cấp " + form.id();
            }
            request.getSession(true).setAttribute(SESSION_FLASH, message);
            redirectToList(request, response);
        } catch (LibraryException e) {
            log.warn("Saving supplier rejected: {}", e.getMessage(), e.getCause());
            request.setAttribute(ATTR_ERROR, e.getMessage());
            request.setAttribute(ATTR_FORM, form);
            request.getRequestDispatcher(VIEW_FORM).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Saving supplier failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void handleDelete(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        String id = optionalText(request.getParameter(PARAM_ID));
        if (id == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        try {
            supplierService().delete(id);
            request.getSession(true).setAttribute(SESSION_FLASH, "Đã xoá nhà cung cấp " + id);
        } catch (LibraryException e) {
            log.warn("Deleting supplier rejected: {}", e.getMessage(), e.getCause());
            request.getSession(true).setAttribute(SESSION_ERROR, e.getMessage());
        } catch (DataAccessException e) {
            log.error("Deleting supplier failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }
        redirectToList(request, response);
    }

    private static Supplier readForm(HttpServletRequest request) {
        return new Supplier(
                optionalText(request.getParameter(PARAM_ID)),
                request.getParameter(PARAM_NAME),
                request.getParameter(PARAM_CONTACT),
                request.getParameter(PARAM_ADDRESS),
                request.getParameter(PARAM_EMAIL));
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
        Object error = session.getAttribute(SESSION_ERROR);
        if (error != null) {
            session.removeAttribute(SESSION_ERROR);
            request.setAttribute(ATTR_ERROR, error);
        }
    }
}
