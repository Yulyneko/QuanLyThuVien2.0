package quanlythuvien.dao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;

/**
 * JDBC implementation of {@link DashboardDao}.
 * <p>
 * One statement with four scalar sub-queries keeps the dashboard to a single
 * round trip. {@code fine_record.paid} is false for both an unpaid and a waived
 * fine, so a waived fine is excluded by its reason column instead of being
 * counted as debt.
 * </p>
 */
public final class JdbcDashboardDao implements DashboardDao {

    private static final Logger log = LoggerFactory.getLogger(JdbcDashboardDao.class);

    static final String COUNTS =
            "SELECT "
                    + "(SELECT COUNT(*) FROM loan "
                    + "WHERE status IN ('BORROWED', 'OVERDUE')) AS active_loans, "
                    + "(SELECT COUNT(*) FROM loan "
                    + "WHERE status = 'PENDING_INSPECTION') AS pending_inspection, "
                    + "(SELECT COUNT(*) FROM fine_record "
                    + "WHERE paid = FALSE AND waived_at IS NULL) AS unpaid_fines, "
                    + "(SELECT COUNT(*) FROM reservation "
                    + "WHERE status = 'PENDING') AS pending_reservations";

    private static final String READ_FAILED = "Không đọc được số liệu dashboard";

    private final ConnectionProvider connectionProvider;

    /**
     * Creates the DAO.
     *
     * @param connectionProvider source of pooled connections
     */
    public JdbcDashboardDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public WorkQueue workQueue() {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(COUNTS);
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                return new WorkQueue(0L, 0L, 0L, 0L);
            }
            WorkQueue queue = new WorkQueue(
                    resultSet.getLong("active_loans"),
                    resultSet.getLong("pending_inspection"),
                    resultSet.getLong("unpaid_fines"),
                    resultSet.getLong("pending_reservations"));
            log.debug("Dashboard work queue: {}", queue);
            return queue;
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
    }
}
