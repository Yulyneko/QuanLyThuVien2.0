package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.JdbcPersonDao;
import quanlythuvien.dao.JdbcReaderDao;
import quanlythuvien.model.Page;
import quanlythuvien.model.ReaderForm;
import quanlythuvien.model.ReaderProfile;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.ClockProvider;
import quanlythuvien.service.LibraryException;
import quanlythuvien.service.ReaderService;
import quanlythuvien.util.DatabaseConnection;
import quanlythuvien.web.SessionRegistry;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Optional;

/**
 * Librarian reader management: list with search, create, edit, lock and the
 * reader profile view.
 * <p>
 * The path sits below {@code /librarian}, so {@code RoleFilter} already limits
 * access to LIBRARIAN and ADMIN. Successful writes use POST-redirect-GET with
 * a flash message; validation failures re-render the form with the submitted
 * values.
 * </p>
 */
public class ReaderServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(ReaderServlet.class);

    static final String LIST_PATH = "/librarian/readers";
    static final String VIEW_LIST = "/WEB-INF/views/reader/list.jsp";
    static final String VIEW_FORM = "/WEB-INF/views/reader/form.jsp";
    static final String VIEW_PROFILE = ProfileView.VIEW;

    static final String PATH_FORM = "/form";
    static final String PATH_PROFILE = "/profile";
    static final String PATH_LOCK = "/lock";

    private static final String PARAM_PAGE = "page";
    private static final String PARAM_QUERY = "q";
    private static final String PARAM_EDIT = "edit";
    private static final String PARAM_ID = "id";
    private static final String PARAM_LOCKED = "locked";
    private static final String PARAM_USERNAME = "username";
    private static final String PARAM_FULL_NAME = "fullName";
    private static final String PARAM_EMAIL = "email";
    private static final String PARAM_PHONE = "phone";
    private static final String PARAM_ADDRESS = "address";
    private static final String PARAM_CARD_NUMBER = "cardNumber";
    private static final String PARAM_READER_TYPE = "readerType";
    private static final String PARAM_MEMBERSHIP_DATE = "membershipDate";
    private static final String PARAM_ACTIVE = "active";
    private static final String PARAM_ACTIVE_PRESENT = "activePresent";
    private static final String PARAM_PASSWORD = "password";

    private static final String ATTR_READERS = "readers";
    private static final String ATTR_FORM = "form";
    private static final String ATTR_QUERY = "query";
    private static final String ATTR_PAGE_NUMBER = "pageNumber";
    private static final String ATTR_TOTAL_PAGES = "totalPages";
    private static final String ATTR_FLASH = "flashMessage";
    private static final String ATTR_ERROR = "errorMessage";

    private static final String SESSION_FLASH = "readerFlash";
    private static final String LOCKED_TRUE = "true";
    private static final String LOCKED_FALSE = "false";
    private static final int FIRST_PAGE = 1;

    /**
     * Reader service for this request. Created per request so the servlet
     * holds no non-serializable state; tests override it.
     *
     * @return reader service backed by the pooled database
     */
    protected ReaderService readerService() {
        ConnectionProvider provider = () -> DatabaseConnection.getInstance().getConnection();
        return new ReaderService(new JdbcPersonDao(provider), new JdbcReaderDao(provider),
                ClockProvider.system());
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
        if (PATH_PROFILE.equals(path)) {
            renderProfile(request, response);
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
        if (PATH_LOCK.equals(path)) {
            handleLock(request, response);
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void renderList(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String keyword = request.getParameter(PARAM_QUERY);
        int pageNumber = parsePage(request.getParameter(PARAM_PAGE));
        try {
            ReaderService service = readerService();
            Page<ReaderProfile> readers = service.page(keyword, pageNumber,
                    ReaderService.DEFAULT_PAGE_SIZE);
            int totalPages = totalPages(readers.total(), readers.size());
            if (readers.page() > totalPages) {
                readers = service.page(keyword, totalPages, ReaderService.DEFAULT_PAGE_SIZE);
            }
            request.setAttribute(ATTR_READERS, readers);
            request.setAttribute(ATTR_PAGE_NUMBER, readers.page());
            request.setAttribute(ATTR_TOTAL_PAGES, totalPages);
            request.setAttribute(ATTR_QUERY, keyword == null ? "" : keyword);
            moveFlash(request);
            request.getRequestDispatcher(VIEW_LIST).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Reader list failed for keyword {}", keyword, e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void renderForm(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String editId = optionalText(request.getParameter(PARAM_EDIT));
        ReaderForm form = new ReaderForm();
        if (editId != null) {
            Optional<ReaderProfile> found = readerService().profile(editId);
            if (found.isPresent()) {
                form = toForm(found.get());
            } else {
                request.setAttribute(ATTR_ERROR, "Không tìm thấy độc giả " + editId);
            }
        }
        request.setAttribute(ATTR_FORM, form);
        moveFlash(request);
        request.getRequestDispatcher(VIEW_FORM).forward(request, response);
    }

    private void renderProfile(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String personId = optionalText(request.getParameter(PARAM_ID));
        if (personId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        boolean found = ProfileView.populate(request, readerService(), personId, LIST_PATH + PATH_PROFILE);
        if (!found) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        request.setAttribute(ProfileView.ATTR_SHOW_LOCK, Boolean.TRUE);
        moveFlash(request);
        request.getRequestDispatcher(VIEW_PROFILE).forward(request, response);
    }

    private void handleSave(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        ReaderForm form = readForm(request);
        ReaderService service = readerService();
        try {
            String message;
            if (form.getPersonId() == null) {
                String personId = service.create(form);
                message = "Đã thêm độc giả " + personId;
            } else {
                service.update(form.getPersonId(), form, actorId(request));
                message = "Đã cập nhật độc giả " + form.getPersonId();
            }
            request.getSession(true).setAttribute(SESSION_FLASH, message);
            redirectToList(request, response);
        } catch (LibraryException e) {
            log.warn("Saving reader rejected: {}", e.getMessage(), e.getCause());
            request.setAttribute(ATTR_ERROR, e.getMessage());
            request.setAttribute(ATTR_FORM, form);
            request.getRequestDispatcher(VIEW_FORM).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Saving reader failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void handleLock(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String personId = optionalText(request.getParameter(PARAM_ID));
        String lockedParam = optionalText(request.getParameter(PARAM_LOCKED));
        if (personId == null || (!LOCKED_TRUE.equals(lockedParam) && !LOCKED_FALSE.equals(lockedParam))) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        boolean locked = LOCKED_TRUE.equals(lockedParam);
        try {
            readerService().lock(personId, locked, actorId(request));
            if (locked) {
                SessionRegistry.invalidateUser(personId);
            }
            String message = locked ? "Đã khoá thẻ độc giả " + personId
                    : "Đã mở khoá thẻ độc giả " + personId;
            request.getSession(true).setAttribute(SESSION_FLASH, message);
            redirectToList(request, response);
        } catch (LibraryException e) {
            log.warn("Locking reader rejected: {}", e.getMessage(), e.getCause());
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        } catch (DataAccessException e) {
            log.error("Locking reader failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private static ReaderForm readForm(HttpServletRequest request) {
        ReaderForm form = new ReaderForm();
        form.setPersonId(optionalText(request.getParameter(PARAM_ID)));
        form.setUsername(optionalText(request.getParameter(PARAM_USERNAME)));
        form.setFullName(request.getParameter(PARAM_FULL_NAME));
        form.setEmail(request.getParameter(PARAM_EMAIL));
        form.setPhone(request.getParameter(PARAM_PHONE));
        form.setAddress(request.getParameter(PARAM_ADDRESS));
        form.setCardNumber(request.getParameter(PARAM_CARD_NUMBER));
        form.setReaderType(request.getParameter(PARAM_READER_TYPE));
        form.setMembershipDate(request.getParameter(PARAM_MEMBERSHIP_DATE));
        form.setActivePresent(request.getParameter(PARAM_ACTIVE_PRESENT) != null);
        form.setActive(request.getParameter(PARAM_ACTIVE) != null);
        form.setPassword(request.getParameter(PARAM_PASSWORD));
        return form;
    }

    private static ReaderForm toForm(ReaderProfile profile) {
        ReaderForm form = new ReaderForm();
        form.setPersonId(profile.getPersonId());
        form.setUsername(profile.getUsername());
        form.setFullName(profile.getFullName());
        form.setEmail(profile.getEmail());
        form.setPhone(profile.getPhone());
        form.setAddress(profile.getAddress());
        form.setCardNumber(profile.getCardNumber());
        form.setReaderType(profile.getReaderType() == null ? null : profile.getReaderType().name());
        form.setMembershipDate(profile.getMembershipDate() == null
                ? null
                : profile.getMembershipDate().toString());
        form.setActive(profile.isActive());
        return form;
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

    private static int parsePage(String rawPage) {
        if (rawPage == null || rawPage.isBlank()) {
            return FIRST_PAGE;
        }
        try {
            return Math.max(Integer.parseInt(rawPage.trim()), FIRST_PAGE);
        } catch (NumberFormatException e) {
            log.debug("Ignoring invalid page parameter '{}'", rawPage);
            return FIRST_PAGE;
        }
    }

    private static int totalPages(long total, int size) {
        if (total <= 0 || size <= 0) {
            return FIRST_PAGE;
        }
        return (int) Math.max(1L, (total + size - 1L) / size);
    }

    private static String optionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * Session person id used as the audit actor.
     *
     * @param request current request
     * @return signed-in person id, or {@code null} outside a session
     */
    private static String actorId(HttpServletRequest request) {
        SessionUser user = LoanWeb.currentUser(request);
        return user == null ? null : user.getPersonId();
    }
}
