package quanlythuvien.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.dao.JdbcReservationDao;
import quanlythuvien.service.ClockProvider;
import quanlythuvien.service.NotificationCenter;
import quanlythuvien.service.NotificationLogObserver;
import quanlythuvien.service.ReservationService;
import quanlythuvien.util.DatabaseConnection;

import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Application lifecycle for the background reservation sweeps.
 * <p>
 * A single daemon thread runs {@link ReservationService#expireHolds()} every
 * five minutes, starting shortly after deployment. A failed tick (for example
 * while the database is down) is logged and the next tick retries, so the
 * schedule never stops because of one error. {@link #contextDestroyed} cancels
 * the schedule and waits briefly for the running tick.
 * </p>
 */
public class AppContextListener implements ServletContextListener {

    private static final Logger log = LoggerFactory.getLogger(AppContextListener.class);

    /** Sweep period in minutes. */
    static final long PERIOD_MINUTES = 5;

    /** Initial delay before the first sweep, in seconds. */
    static final long INITIAL_DELAY_SECONDS = 30;

    private static final long PERIOD_SECONDS = TimeUnit.MINUTES.toSeconds(PERIOD_MINUTES);
    private static final long SHUTDOWN_WAIT_SECONDS = 5;
    private static final String THREAD_NAME = "reservation-expiry";

    private ScheduledExecutorService scheduler;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        NotificationCenter.shared().subscribe(new NotificationLogObserver(
                () -> DatabaseConnection.getInstance().getConnection()));
        scheduler = Executors.newSingleThreadScheduledExecutor(this::newDaemonThread);
        scheduler.scheduleAtFixedRate(this::sweep, INITIAL_DELAY_SECONDS, PERIOD_SECONDS,
                TimeUnit.SECONDS);
        log.info("Reservation expiry sweep scheduled every {} minutes", PERIOD_MINUTES);
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if (scheduler == null) {
            return;
        }
        scheduler.shutdownNow();
        try {
            if (!scheduler.awaitTermination(SHUTDOWN_WAIT_SECONDS, TimeUnit.SECONDS)) {
                log.warn("Reservation expiry sweep did not stop within {} seconds",
                        SHUTDOWN_WAIT_SECONDS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Interrupted while stopping the reservation expiry sweep", e);
        }
    }

    private void sweep() {
        try {
            int expired = service().expireHolds();
            log.info("Reservation expiry sweep finished, {} hold(s) due", expired);
        } catch (RuntimeException e) {
            log.error("Reservation expiry sweep failed; retrying next tick", e);
        }
    }

    private static ReservationService service() {
        ConnectionProvider provider = () -> DatabaseConnection.getInstance().getConnection();
        return new ReservationService(new JdbcReservationDao(provider), ClockProvider.system());
    }

    private Thread newDaemonThread(Runnable runnable) {
        Thread thread = new Thread(runnable, THREAD_NAME);
        thread.setDaemon(true);
        return thread;
    }
}
