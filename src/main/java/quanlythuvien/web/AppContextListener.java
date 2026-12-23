package quanlythuvien.web;

import ch.qos.logback.classic.LoggerContext;
import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.dao.JdbcLoanDao;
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
 * Application lifecycle for the background sweeps.
 * <p>
 * A single daemon thread, every five minutes, expires holds that passed their
 * 72-hour window ({@link ReservationService#expireHolds()}) and moves loans past
 * their due date to {@code OVERDUE}. A failed tick (for example while the
 * database is down) is logged and the next tick retries, so the schedule never
 * stops because of one error. {@link #contextDestroyed} cancels the schedule,
 * waits briefly for the running tick and closes the connection pool.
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
        if (Boolean.parseBoolean(System.getenv("COOKIE_SECURE"))) {
            event.getServletContext().getSessionCookieConfig().setSecure(true);
            log.info("Session cookie marked Secure (HTTPS deployment)");
        }
        NotificationCenter.shared().subscribe(new NotificationLogObserver(
                () -> DatabaseConnection.getInstance().getConnection()));
        scheduler = Executors.newSingleThreadScheduledExecutor(this::newDaemonThread);
        scheduler.scheduleAtFixedRate(this::sweep, INITIAL_DELAY_SECONDS, PERIOD_SECONDS,
                TimeUnit.SECONDS);
        log.info("Reservation expiry sweep scheduled every {} minutes", PERIOD_MINUTES);
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        stopSweep();
        closePool();
        stopMysqlCleanupThread();
        stopLogging();
    }

    private void stopSweep() {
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

    /**
     * Closes the Hikari pool so an undeploy or redeploy does not leak
     * connections and pool threads. {@code DatabaseConnection} lives in the
     * web application class loader, so a surviving pool would also keep the
     * old class loader alive.
     */
    private static void closePool() {
        try {
            DatabaseConnection.getInstance().closePool();
            log.info("Database pool closed on context shutdown");
        } catch (RuntimeException e) {
            log.warn("Could not close the database pool on shutdown", e);
        }
    }

    /**
     * Stops the Connector/J abandoned-connection cleanup thread. The driver
     * starts it with the web application class loader as its context class
     * loader; if it survives undeploy, every cleanup tick tries to load
     * resources through the stopped webapp class loader and Tomcat logs
     * {@code IllegalStateException: Illegal access} on the
     * {@code mysql-cj-abandoned-connection-cleanup} thread.
     */
    private static void stopMysqlCleanupThread() {
        try {
            AbandonedConnectionCleanupThread.checkedShutdown();
            log.info("MySQL abandoned-connection cleanup thread stopped");
        } catch (RuntimeException e) {
            log.warn("Could not stop the MySQL abandoned-connection cleanup thread", e);
        }
    }

    /**
     * Stops the Logback context of this web application. The three async
     * appenders keep worker threads named {@code AsyncAppender-Worker-*};
     * stopping the context drains and terminates them so Tomcat does not
     * report them as leaked threads on undeploy or redeploy.
     */
    private static void stopLogging() {
        try {
            if (LoggerFactory.getILoggerFactory() instanceof LoggerContext) {
                ((LoggerContext) LoggerFactory.getILoggerFactory()).stop();
            }
        } catch (RuntimeException e) {
            log.warn("Could not stop the logging context on shutdown", e);
        }
    }

    private void sweep() {
        try {
            int expired = service().expireHolds();
            log.info("Reservation expiry sweep finished, {} hold(s) due", expired);
        } catch (RuntimeException e) {
            log.error("Reservation expiry sweep failed; retrying next tick", e);
        }
        try {
            int overdue = loanDao().markOverdue();
            log.info("Overdue sweep finished, {} loan(s) moved to OVERDUE", overdue);
        } catch (RuntimeException e) {
            log.error("Overdue sweep failed; retrying next tick", e);
        }
    }

    private static ConnectionProvider provider() {
        return () -> DatabaseConnection.getInstance().getConnection();
    }

    private static ReservationService service() {
        ConnectionProvider provider = provider();
        return new ReservationService(new JdbcReservationDao(provider), ClockProvider.system());
    }

    private static JdbcLoanDao loanDao() {
        ConnectionProvider provider = provider();
        return new JdbcLoanDao(provider, new JdbcReservationDao(provider));
    }

    private Thread newDaemonThread(Runnable runnable) {
        Thread thread = new Thread(runnable, THREAD_NAME);
        thread.setDaemon(true);
        return thread;
    }
}
