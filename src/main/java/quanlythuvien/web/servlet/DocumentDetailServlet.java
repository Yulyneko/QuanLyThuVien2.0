package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.JdbcDocumentDao;
import quanlythuvien.model.Document;
import quanlythuvien.service.CatalogService;
import quanlythuvien.service.doctype.DocumentType;
import quanlythuvien.service.doctype.DocumentTypes;
import quanlythuvien.util.DatabaseConnection;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import java.util.Optional;

/**
 * Public document detail page: classification code plus checkout availability
 * and, when an {@code ebook_detail} row exists, a validated ebook link.
 */
public class DocumentDetailServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(DocumentDetailServlet.class);

    private static final String VIEW = "/WEB-INF/views/catalog/detail.jsp";
    private static final String PARAM_ID = "id";

    private static final String ATTR_DOCUMENT = "document";
    private static final String ATTR_EBOOK_LINK = "ebookLink";
    private static final String ATTR_LOCATIONS = "locations";
    private static final String ATTR_DOCUMENT_TYPE = "documentType";
    private static final String ATTR_TYPE_DESCRIPTION = "typeDescription";
    private static final String ATTR_RESERVABLE = "reservable";

    private static final String HTTP_SCHEME = "http://";
    private static final String HTTPS_SCHEME = "https://";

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
        String documentId = request.getParameter(PARAM_ID);
        if (documentId == null || documentId.isBlank()) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Thiếu mã tài liệu");
            return;
        }
        try {
            Optional<Document> document = catalogService().find(documentId);
            if (document.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy tài liệu");
                return;
            }
            request.setAttribute(ATTR_DOCUMENT, document.get());
            request.setAttribute(ATTR_EBOOK_LINK, safeEbookLink(document.get().ebookLink()));
            request.setAttribute(ATTR_LOCATIONS, catalogService().locations(documentId));
            DocumentType type = DocumentTypes.of(document.get().getDocType());
            request.setAttribute(ATTR_DOCUMENT_TYPE, type);
            request.setAttribute(ATTR_TYPE_DESCRIPTION, type.describe(document.get()));
            request.setAttribute(ATTR_RESERVABLE, type.isReservable());
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Document detail failed for id {}", documentId, e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Allows only absolute http(s) links, so a stored {@code javascript:} URL
     * cannot become an XSS vector.
     *
     * @param rawLink stored download link, may be {@code null}
     * @return the link when it uses http/https, otherwise {@code null}
     */
    static String safeEbookLink(String rawLink) {
        if (rawLink == null) {
            return null;
        }
        String link = rawLink.trim();
        String lower = link.toLowerCase(Locale.ROOT);
        return lower.startsWith(HTTP_SCHEME) || lower.startsWith(HTTPS_SCHEME) ? link : null;
    }
}
