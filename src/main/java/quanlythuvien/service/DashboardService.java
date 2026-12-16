package quanlythuvien.service;

import quanlythuvien.dao.DashboardDao;
import quanlythuvien.dao.DashboardDao.WorkQueue;

import java.util.Objects;

/**
 * Read-side use case behind the dashboard.
 * <p>
 * The servlet only renders what this service returns, so the four counters
 * stay in one place and the work-queue rules (which loan states count, how a
 * waived fine is excluded) live next to their SQL instead of a JSP.
 * </p>
 */
public final class DashboardService {

    private final DashboardDao dashboardDao;

    /**
     * Creates the service.
     *
     * @param dashboardDao work-queue counters
     */
    public DashboardService(DashboardDao dashboardDao) {
        this.dashboardDao = Objects.requireNonNull(dashboardDao, "dashboardDao");
    }

    /**
     * Current work-queue counters.
     *
     * @return the four counters shown on the dashboard
     * @throws quanlythuvien.dao.DataAccessException when the query fails
     */
    public WorkQueue workQueue() {
        return dashboardDao.workQueue();
    }
}
