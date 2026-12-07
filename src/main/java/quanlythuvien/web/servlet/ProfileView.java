package quanlythuvien.web.servlet;

import quanlythuvien.model.LoanHistory;
import quanlythuvien.model.Page;
import quanlythuvien.model.ReaderProfile;
import quanlythuvien.service.ReaderService;

import javax.servlet.http.HttpServletRequest;
import java.util.Optional;

/**
 * Builds the request attributes shared by the librarian and self profile
 * pages: profile fields, quota numbers and one page of loan history.
 */
final class ProfileView {

    static final String VIEW = "/WEB-INF/views/reader/profile.jsp";
    static final String ATTR_PROFILE = "profile";
    static final String ATTR_CURRENT_LOANS = "currentLoans";
    static final String ATTR_REMAINING_QUOTA = "remainingQuota";
    static final String ATTR_HISTORY = "history";
    static final String ATTR_PAGE_NUMBER = "pageNumber";
    static final String ATTR_TOTAL_PAGES = "totalPages";
    static final String ATTR_SHOW_LOCK = "showLock";
    static final String ATTR_PROFILE_PATH = "profilePath";
    static final String ATTR_ID_PARAM = "profileIdParam";

    private static final String PARAM_PAGE = "page";
    private static final int FIRST_PAGE = 1;

    private ProfileView() {
    }

    /**
     * Loads the reader and sets the profile, quota and history attributes.
     *
     * @param request     current request
     * @param service     reader service
     * @param personId    person primary key
     * @param profilePath context-relative path of this profile page, used by
     *                    the history pager
     * @return true when the reader exists
     */
    static boolean populate(HttpServletRequest request, ReaderService service,
                            String personId, String profilePath) {
        Optional<ReaderProfile> found = service.profile(personId);
        if (found.isEmpty()) {
            return false;
        }
        ReaderProfile profile = found.get();
        int pageNumber = parsePage(request.getParameter(PARAM_PAGE));
        Page<LoanHistory> history = service.history(profile.getPersonId(), pageNumber,
                ReaderService.DEFAULT_PAGE_SIZE);
        int totalPages = totalPages(history.total(), history.size());
        if (history.page() > totalPages) {
            history = service.history(profile.getPersonId(), totalPages,
                    ReaderService.DEFAULT_PAGE_SIZE);
        }
        request.setAttribute(ATTR_PROFILE, profile);
        request.setAttribute(ATTR_CURRENT_LOANS, service.currentLoans(profile.getPersonId()));
        request.setAttribute(ATTR_REMAINING_QUOTA, service.remainingQuota(profile.getPersonId()));
        request.setAttribute(ATTR_HISTORY, history);
        request.setAttribute(ATTR_PAGE_NUMBER, history.page());
        request.setAttribute(ATTR_TOTAL_PAGES, totalPages);
        request.setAttribute(ATTR_PROFILE_PATH, profilePath);
        // The self profile resolves the reader from the session, so its pager
        // links must not carry an unused id parameter.
        request.setAttribute(ATTR_ID_PARAM, !ProfileServlet.PATH.equals(profilePath));
        request.setAttribute(ATTR_SHOW_LOCK, Boolean.FALSE);
        return true;
    }

    private static int parsePage(String rawPage) {
        if (rawPage == null || rawPage.isBlank()) {
            return FIRST_PAGE;
        }
        try {
            return Math.max(Integer.parseInt(rawPage.trim()), FIRST_PAGE);
        } catch (NumberFormatException e) {
            return FIRST_PAGE;
        }
    }

    private static int totalPages(long total, int size) {
        if (total <= 0 || size <= 0) {
            return FIRST_PAGE;
        }
        return (int) Math.max(1L, (total + size - 1L) / size);
    }
}
