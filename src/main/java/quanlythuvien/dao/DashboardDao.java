package quanlythuvien.dao;

/**
 * Read-side counts for the librarian work queues on the dashboard.
 * <p>
 * The four numbers answer "what needs attention today": loans still out,
 * returns waiting for an inspection, unpaid fines and reservations waiting for
 * a copy. They are aggregates only; no reader name leaves this DAO.
 * </p>
 */
@FunctionalInterface
public interface DashboardDao {

    /**
     * Reads the four work-queue counters in one round trip.
     *
     * @return current counters
     * @throws DataAccessException when the query fails
     */
    WorkQueue workQueue();

    /**
     * Work-queue counters shown on the dashboard.
     *
     * @param activeLoans         loans still {@code BORROWED} or {@code OVERDUE}
     * @param pendingInspection   returns waiting for a post-return inspection
     * @param unpaidFines         fines not paid and not waived
     * @param pendingReservations reservations in {@code PENDING}
     */
    record WorkQueue(long activeLoans, long pendingInspection, long unpaidFines,
                     long pendingReservations) {

        /**
         * Bean-style accessor so JSP EL can read the counter.
         *
         * @return loans still {@code BORROWED} or {@code OVERDUE}
         */
        public long getActiveLoans() {
            return activeLoans;
        }

        /**
         * Bean-style accessor so JSP EL can read the counter.
         *
         * @return returns waiting for a post-return inspection
         */
        public long getPendingInspection() {
            return pendingInspection;
        }

        /**
         * Bean-style accessor so JSP EL can read the counter.
         *
         * @return fines not paid and not waived
         */
        public long getUnpaidFines() {
            return unpaidFines;
        }

        /**
         * Bean-style accessor so JSP EL can read the counter.
         *
         * @return reservations in {@code PENDING}
         */
        public long getPendingReservations() {
            return pendingReservations;
        }
    }
}
