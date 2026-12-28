package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.JdbcDocumentDao;
import quanlythuvien.model.Document;
import quanlythuvien.model.Page;
import quanlythuvien.service.CatalogService;
import quanlythuvien.service.doctype.DocumentTypes;
import quanlythuvien.util.DatabaseConnection;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;

/**
 * Public catalog search. {@code /catalog} sits outside the role-protected
 * prefixes, so guests may browse; the layout offers login for actions that need
 * an account.
 * <p>
 * Page numbers are 1-based in the query string and in the UI.
 * </p>
 */
public class CatalogServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(CatalogServlet.class);

    private static final String VIEW = "/WEB-INF/views/catalog/list.jsp";
    private static final String PARAM_KEYWORD = "q";
    private static final String PARAM_CATEGORY = "category";
    private static final String PARAM_DOC_TYPE = "docType";
    private static final String PARAM_AVAILABLE = "available";
    private static final String PARAM_SORT = "sort";
    private static final String PARAM_PAGE = "page";
    private static final String AVAILABLE_FLAG = "1";

    private static final String ATTR_RESULT = "result";
    private static final String ATTR_TOTAL_PAGES = "totalPages";
    private static final String ATTR_QUERY = "query";
    private static final String ATTR_CATEGORY = "selectedCategory";
    private static final String ATTR_CATEGORIES = "categories";
    private static final String ATTR_DOC_TYPE = "selectedDocType";
    private static final String ATTR_AVAILABLE_ONLY = "availableOnly";
    private static final String ATTR_SORT = "selectedSort";
    private static final String ATTR_DOC_TYPES = "documentTypes";

    /**
     * Catalog service for this request. Constructed per request so the servlet
     * holds no non-serializable state; unit tests override it with a fake DAO.
     *
     * @return catalog service backed by the pooled database
     */
    protected CatalogService catalogService() {
        return new CatalogService(new JdbcDocumentDao(
                () -> DatabaseConnection.getInstance().getConnection()));
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String keyword = request.getParameter(PARAM_KEYWORD);
        String categoryId = request.getParameter(PARAM_CATEGORY);
        String docType = request.getParameter(PARAM_DOC_TYPE);
        boolean availableOnly = AVAILABLE_FLAG.equals(request.getParameter(PARAM_AVAILABLE));
        String sort = request.getParameter(PARAM_SORT);
        int pageNumber = parsePage(request.getParameter(PARAM_PAGE));
        try {
            CatalogService service = catalogService();
            Page<Document> result = service.page(keyword, categoryId, docType,
                    availableOnly, sort, pageNumber, CatalogService.DEFAULT_PAGE_SIZE);
            int totalPages = totalPages(result.total(), result.size());
            if (result.page() > totalPages) {
                pageNumber = totalPages;
                result = service.page(keyword, categoryId, docType,
                        availableOnly, sort, pageNumber, CatalogService.DEFAULT_PAGE_SIZE);
            }
            request.setAttribute(ATTR_RESULT, result);
            request.setAttribute(ATTR_TOTAL_PAGES, totalPages);
            request.setAttribute(ATTR_QUERY, keyword == null ? "" : keyword);
            request.setAttribute(ATTR_CATEGORY, categoryId == null ? "" : categoryId);
            request.setAttribute(ATTR_CATEGORIES, service.categories());
            request.setAttribute(ATTR_DOC_TYPE,
                    docType == null ? "" : docType.trim().toUpperCase(Locale.ROOT));
            request.setAttribute(ATTR_AVAILABLE_ONLY, availableOnly);
            request.setAttribute(ATTR_SORT, selectedSort(sort));
            request.setAttribute(ATTR_DOC_TYPES, DocumentTypes.all());
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Catalog search failed for keyword {}", keyword, e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private static String selectedSort(String sort) {
        String value = sort == null ? "" : sort.trim();
        if (CatalogService.SORT_NEWEST.equalsIgnoreCase(value)) {
            return CatalogService.SORT_NEWEST;
        }
        if (CatalogService.SORT_AVAILABLE.equalsIgnoreCase(value)) {
            return CatalogService.SORT_AVAILABLE;
        }
        return CatalogService.SORT_TITLE;
    }

    private static int parsePage(String rawPage) {
        if (rawPage == null || rawPage.isBlank()) {
            return 1;
        }
        try {
            return Math.max(Integer.parseInt(rawPage.trim()), 1);
        } catch (NumberFormatException e) {
            log.debug("Ignoring invalid page parameter '{}'", rawPage);
            return 1;
        }
    }

    private static int totalPages(long total, int size) {
        if (total <= 0 || size <= 0) {
            return 1;
        }
        return (int) Math.max(1L, (total + size - 1L) / size);
    }
}
