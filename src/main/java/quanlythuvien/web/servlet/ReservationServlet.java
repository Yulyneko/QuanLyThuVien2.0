package quanlythuvien.web.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.model.Page;
import quanlythuvien.model.ReservationStatus;
import quanlythuvien.model.ReservationSummary;
import quanlythuvien.model.SessionUser;
import quanlythuvien.service.LibraryException;
import quanlythuvien.service.ReservationService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Reservation screens: the reader's own queue at {@code /reader/reservations},
 * the librarian list at {@code /librarian/reservations} and the manual expiry
 * trigger at {@code /admin/reservations/expire}.
 * <p>
 * Reader identity always comes from the session; request parameters only carry
 * the document or reservation being acted on. Every POST follows
 * redirect-after-post with a flash message.
 * </p>
 */
public class ReservationServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger log = LoggerFactory.getLogger(ReservationServlet.class);

    static final String VIEW = "/WEB-INF/views/reservation/list.jsp";
    static final String READER_PATH = "/reader/reservations";
    static final String LIBRARIAN_PATH = "/librarian/reservations";
    static final String EXPIRE_PATH = "/admin/reservations/expire";

    private static final String PARAM_PAGE = "page";
    private static final String PARAM_STATUS = "status";
    private static final String PARAM_ACTION = "action";
    private static final String PARAM_DOCUMENT_ID = "documentId";
    private static final String PARAM_RESERVATION_ID = "reservationId";

    private static final String ACTION_PLACE = "place";
    private static final String ACTION_CANCEL = "cancel";

    private static final String PLACE_FLASH =
            "Đã đặt trước. Khi có bản, thư viện sẽ giữ sách 72 giờ.";
    private static final String CANCEL_FLASH = "Đã huỷ đặt trước.";
    private static final String INVALID_ACTION = "Thao tác không hợp lệ";

    /**
     * Reservation service for this request; tests override it.
     *
     * @return production service
     */
    protected ReservationService reservationService() {
        return ReservationWeb.service();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String path = request.getServletPath();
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
        if (EXPIRE_PATH.equals(path)) {
            expireHolds(request, response);
            return;
        }
        SessionUser user = ReservationWeb.currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (READER_PATH.equals(path)) {
            handleReaderPost(request, response, user);
            return;
        }
        if (LIBRARIAN_PATH.equals(path)) {
            handleLibrarianPost(request, response, user);
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void renderReader(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = ReservationWeb.currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        try {
            request.setAttribute("reservations",
                    reservationService().byReader(user.getPersonId()));
            request.setAttribute("readerView", Boolean.TRUE);
            ReservationWeb.moveFlash(request);
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Reader reservation list failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void renderLibrarian(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        ReservationStatus status = ReservationWeb.parseStatus(request.getParameter(PARAM_STATUS));
        int pageNumber = ReservationWeb.parsePage(request.getParameter(PARAM_PAGE));
        try {
            Page<ReservationSummary> reservations = reservationService().page(status, pageNumber,
                    ReservationService.DEFAULT_PAGE_SIZE);
            int totalPages = ReservationWeb.totalPages(reservations.getTotal(),
                    reservations.getSize());
            if (reservations.getPage() > totalPages) {
                reservations = reservationService().page(status, totalPages,
                        ReservationService.DEFAULT_PAGE_SIZE);
            }
            request.setAttribute("reservations", reservations);
            request.setAttribute("statuses", ReservationWeb.statusOptions());
            request.setAttribute("selectedStatus", status == null ? "" : status.name());
            request.setAttribute("totalPages", totalPages);
            request.setAttribute("readerView", Boolean.FALSE);
            ReservationWeb.moveFlash(request);
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (DataAccessException e) {
            log.error("Reservation list failed", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void handleReaderPost(HttpServletRequest request, HttpServletResponse response,
                                  SessionUser user) throws ServletException, IOException {
        String action = ReservationWeb.text(request.getParameter(PARAM_ACTION));
        try {
            if (ACTION_PLACE.equals(action)) {
                reservationService().place(user.getPersonId(),
                        request.getParameter(PARAM_DOCUMENT_ID));
                ReservationWeb.flash(request, PLACE_FLASH);
            } else if (ACTION_CANCEL.equals(action)) {
                reservationService().cancel(request.getParameter(PARAM_RESERVATION_ID),
                        user.getPersonId());
                ReservationWeb.flash(request, CANCEL_FLASH);
            } else {
                ReservationWeb.flashError(request, INVALID_ACTION);
            }
        } catch (LibraryException e) {
            ReservationWeb.flashError(request, e.getMessage());
        } catch (DataAccessException e) {
            log.error("Reservation action failed for reader {}", user.getPersonId(), e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }
        ReservationWeb.redirect(request, response, READER_PATH);
    }

    private void handleLibrarianPost(HttpServletRequest request, HttpServletResponse response,
                                     SessionUser user) throws ServletException, IOException {
        String action = ReservationWeb.text(request.getParameter(PARAM_ACTION));
        try {
            if (ACTION_CANCEL.equals(action)) {
                reservationService().cancel(request.getParameter(PARAM_RESERVATION_ID),
                        user.getPersonId());
                ReservationWeb.flash(request, CANCEL_FLASH);
            } else {
                ReservationWeb.flashError(request, INVALID_ACTION);
            }
        } catch (LibraryException e) {
            ReservationWeb.flashError(request, e.getMessage());
        } catch (DataAccessException e) {
            log.error("Reservation action failed for librarian {}", user.getPersonId(), e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }
        ReservationWeb.redirect(request, response, LIBRARIAN_PATH);
    }

    private void expireHolds(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = ReservationWeb.currentUser(request);
        if (user == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        try {
            int expired = reservationService().expireHolds();
            ReservationWeb.flash(request,
                    "Đã xử lý " + expired + " lượt đặt trước hết hạn.");
        } catch (DataAccessException e) {
            log.error("Manual reservation expiry failed for {}", user.getPersonId(), e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }
        ReservationWeb.redirect(request, response, LIBRARIAN_PATH);
    }
}
