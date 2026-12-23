package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.JdbcCategoryDao;
import quanlythuvien.dao.JdbcCopyDao;
import quanlythuvien.dao.JdbcDocumentDao;
import quanlythuvien.dao.JdbcDocumentWriteDao;
import quanlythuvien.dao.JdbcReferenceDao;
import quanlythuvien.model.Document;
import quanlythuvien.model.DocumentForm;
import quanlythuvien.model.Page;
import quanlythuvien.service.CatalogAdminService;
import quanlythuvien.service.CatalogService;
import quanlythuvien.service.LibraryException;
import quanlythuvien.util.DatabaseConnection;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Arrays;

/**
 * Librarian document management: list, create, edit and add physical copies.
 * <p>
 * The path sits below {@code /librarian}, so {@code RoleFilter} already limits
 * access to LIBRARIAN and ADMIN; the servlet does not repeat that check.
 * Successful writes use POST-redirect-GET with a flash message. Validation
 * failures re-render the page with the message and the submitted values.
 * </p>
 */
public class DocumentFormServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(DocumentFormServlet.class);

    static final String VIEW = "/WEB-INF/views/catalog/form.jsp";
    static final String PATH_COPY = "/copy";
    static final String LIST_PATH = "/librarian/documents";

    private static final String PARAM_PAGE = "page";
    private static final String PARAM_EDIT = "edit";
    private static final String PARAM_ID = "id";
    private static final String PARAM_TITLE = "title";
    private static final String PARAM_DOC_TYPE = "docType";
    private static final String PARAM_CATEGORY = "categoryId";
    private static final String PARAM_PUBLISHER = "publisherId";
    private static final String PARAM_PUBLISH_YEAR = "publishYear";
    private static final String PARAM_PRICE = "price";
    private static final String PARAM_LOAN_POLICY = "loanPolicyId";
    private static final String PARAM_DESCRIPTION = "description";
    private static final String PARAM_ISBN = "isbn";
    private static final String PARAM_EDITION = "edition";
    private static final String PARAM_PAGE_COUNT = "pageCount";
    private static final String PARAM_ISSUE_NUMBER = "issueNumber";
    private static final String PARAM_FREQUENCY = "frequency";
    private static final String PARAM_FILE_FORMAT = "fileFormat";
    private static final String PARAM_FILE_SIZE_MB = "fileSizeMb";
    private static final String PARAM_DOWNLOAD_LINK = "downloadLink";
    private static final String PARAM_INSTITUTION = "institution";
    private static final String PARAM_RESEARCH_FIELD = "researchField";
    private static final String PARAM_DOCUMENT_ID = "documentId";
    private static final String PARAM_BARCODE = "barcode";
    private static final String PARAM_SLOT = "slotId";
    private static final String PARAM_AUTHOR_IDS = "authorIds";

    static final String ATTR_DOCUMENTS = "documents";
    static final String ATTR_FORM = "form";
    static final String ATTR_CATEGORIES = "categories";
    static final String ATTR_PUBLISHERS = "publishers";
    static final String ATTR_LOAN_POLICIES = "loanPolicies";
    static final String ATTR_AUTHORS = "authors";
    static final String ATTR_DOCUMENT_TYPES = "documentTypes";
    static final String ATTR_SLOTS = "slots";
    static final String ATTR_FLASH = "flashMessage";
    static final String ATTR_ERROR = "errorMessage";
    static final String ATTR_COPY_DOCUMENT = "copyDocumentId";
    static final String ATTR_COPY_BARCODE = "copyBarcode";
    static final String ATTR_COPY_SLOT = "copySlotId";
    static final String ATTR_TOTAL_PAGES = "totalPages";
    static final String ATTR_PAGE_NUMBER = "pageNumber";

    private static final String SESSION_FLASH = "documentFlash";
    private static final int LIST_PAGE_SIZE = 20;
    private static final int FIRST_PAGE = 1;

    /**
     * Catalog read service for the document list. Created per request so the
     * servlet holds no non-serializable state; tests override it.
     *
     * @return catalog service backed by the pooled database
     */
    protected CatalogService catalogService() {
        return new CatalogService(new JdbcDocumentDao(connectionProvider()));
    }

    /**
     * Write service for the forms. Created per request; tests override it.
     *
     * @return admin service backed by the pooled database
     */
    protected CatalogAdminService adminService() {
        ConnectionProvider provider = connectionProvider();
        return new CatalogAdminService(
                new JdbcDocumentWriteDao(provider),
                new JdbcCategoryDao(provider),
                new JdbcCopyDao(provider),
                new JdbcReferenceDao(provider));
    }

    private static ConnectionProvider connectionProvider() {
        return () -> DatabaseConnection.getInstance().getConnection();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (PATH_COPY.equals(request.getPathInfo())) {
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }
        String editId = request.getParameter(PARAM_EDIT);
        DocumentForm form = adminService().findDocument(editId).orElseGet(DocumentForm::new);
        render(request, response, form);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (PATH_COPY.equals(request.getPathInfo())) {
            handleAddCopy(request, response);
            return;
        }
        handleSave(request, response);
    }

    private void handleSave(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        DocumentForm form = readForm(request);
        try {
            String message;
            if (form.getDocumentId() == null) {
                String documentId = adminService().createDocument(form);
                message = "Đã thêm tài liệu " + documentId;
            } else {
                adminService().updateDocument(form.getDocumentId(), form);
                message = "Đã cập nhật tài liệu " + form.getDocumentId();
            }
            request.getSession(true).setAttribute(SESSION_FLASH, message);
            redirectToList(request, response);
        } catch (LibraryException e) {
            log.warn("Saving document rejected: {}", e.getMessage(), e.getCause());
            request.setAttribute(ATTR_ERROR, e.getMessage());
            render(request, response, form);
        } catch (DataAccessException e) {
            log.error("Saving document failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void handleAddCopy(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String documentId = request.getParameter(PARAM_DOCUMENT_ID);
        String barcode = request.getParameter(PARAM_BARCODE);
        String slotId = request.getParameter(PARAM_SLOT);
        try {
            String copyId = adminService().addCopy(documentId, barcode, slotId);
            request.getSession(true).setAttribute(SESSION_FLASH, "Đã thêm bản sao " + copyId);
            redirectToList(request, response);
        } catch (LibraryException e) {
            log.warn("Adding copy rejected: {}", e.getMessage(), e.getCause());
            request.setAttribute(ATTR_ERROR, e.getMessage());
            request.setAttribute(ATTR_COPY_DOCUMENT, documentId);
            request.setAttribute(ATTR_COPY_BARCODE, barcode);
            request.setAttribute(ATTR_COPY_SLOT, slotId);
            render(request, response, new DocumentForm());
        } catch (DataAccessException e) {
            log.error("Adding copy failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void render(HttpServletRequest request, HttpServletResponse response, DocumentForm form)
            throws ServletException, IOException {
        CatalogAdminService adminService = adminService();
        int pageNumber = parsePage(request.getParameter(PARAM_PAGE));
        Page<Document> documents = catalogService().page(null, null, pageNumber, LIST_PAGE_SIZE);
        request.setAttribute(ATTR_DOCUMENTS, documents);
        request.setAttribute(ATTR_PAGE_NUMBER, documents.page());
        request.setAttribute(ATTR_TOTAL_PAGES, totalPages(documents.total(), documents.size()));
        request.setAttribute(ATTR_FORM, form);
        request.setAttribute(ATTR_CATEGORIES, adminService.categories());
        request.setAttribute(ATTR_PUBLISHERS, adminService.publishers());
        request.setAttribute(ATTR_LOAN_POLICIES, adminService.loanPolicies());
        request.setAttribute(ATTR_AUTHORS, adminService.authors());
        request.setAttribute(ATTR_DOCUMENT_TYPES, adminService.documentTypes());
        request.setAttribute(ATTR_SLOTS, adminService.slots());
        Object flash = takeFlash(request);
        if (flash != null) {
            request.setAttribute(ATTR_FLASH, flash);
        }
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    private static DocumentForm readForm(HttpServletRequest request) {
        DocumentForm form = new DocumentForm();
        form.setDocumentId(optionalText(request.getParameter(PARAM_ID)));
        form.setTitle(request.getParameter(PARAM_TITLE));
        form.setDocType(request.getParameter(PARAM_DOC_TYPE));
        form.setCategoryId(request.getParameter(PARAM_CATEGORY));
        form.setPublisherId(request.getParameter(PARAM_PUBLISHER));
        form.setPublishYear(request.getParameter(PARAM_PUBLISH_YEAR));
        form.setPrice(request.getParameter(PARAM_PRICE));
        form.setLoanPolicyId(request.getParameter(PARAM_LOAN_POLICY));
        form.setDescription(request.getParameter(PARAM_DESCRIPTION));
        form.setIsbn(request.getParameter(PARAM_ISBN));
        form.setEdition(request.getParameter(PARAM_EDITION));
        form.setPageCount(request.getParameter(PARAM_PAGE_COUNT));
        form.setIssueNumber(request.getParameter(PARAM_ISSUE_NUMBER));
        form.setFrequency(request.getParameter(PARAM_FREQUENCY));
        form.setFileFormat(request.getParameter(PARAM_FILE_FORMAT));
        form.setFileSizeMb(request.getParameter(PARAM_FILE_SIZE_MB));
        form.setDownloadLink(request.getParameter(PARAM_DOWNLOAD_LINK));
        form.setInstitution(request.getParameter(PARAM_INSTITUTION));
        form.setResearchField(request.getParameter(PARAM_RESEARCH_FIELD));
        String[] authorIds = request.getParameterValues(PARAM_AUTHOR_IDS);
        if (authorIds != null) {
            form.setAuthorIds(Arrays.asList(authorIds));
        }
        return form;
    }

    private static void redirectToList(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        String target = request.getContextPath() + LIST_PATH;
        response.sendRedirect(response.encodeRedirectURL(target));
    }

    private static Object takeFlash(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object flash = session.getAttribute(SESSION_FLASH);
        if (flash != null) {
            session.removeAttribute(SESSION_FLASH);
        }
        return flash;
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
}
