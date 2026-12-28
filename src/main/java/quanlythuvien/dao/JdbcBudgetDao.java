package quanlythuvien.dao;

import quanlythuvien.model.Budget;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC implementation of {@link BudgetDao}.
 */
public final class JdbcBudgetDao implements BudgetDao {

    private static final String FIND_ALL_SQL =
            "SELECT id, fiscal_year, total_amount, spent_amount FROM budget "
                    + "ORDER BY fiscal_year DESC";

    private static final String FIND_BY_ID_SQL =
            "SELECT id, fiscal_year, total_amount, spent_amount FROM budget WHERE id = ?";

    private static final String FIND_BY_YEAR_SQL =
            "SELECT id, fiscal_year, total_amount, spent_amount FROM budget WHERE fiscal_year = ?";

    private static final String INSERT_SQL =
            "INSERT INTO budget (id, fiscal_year, total_amount, spent_amount) VALUES (?, ?, ?, 0)";

    private static final String UPDATE_TOTAL_SQL =
            "UPDATE budget SET total_amount = ? WHERE id = ?";

    private static final String COMMITTED_SQL =
            "SELECT COALESCE(SUM(total_cost), 0) FROM purchase_order "
                    + "WHERE status = 'APPROVED' AND YEAR(order_date) = ?";

    private static final String READ_FAILED = "Không đọc được danh sách ngân sách";
    private static final String FIND_FAILED = "Không đọc được ngân sách";
    private static final String SAVE_FAILED = "Không lưu được ngân sách";
    private static final String COMMITTED_FAILED = "Không tính được ngân sách đã cam kết";

    private final ConnectionProvider connectionProvider;

    /**
     * Creates the DAO.
     *
     * @param connectionProvider source of pooled connections
     */
    public JdbcBudgetDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public List<Budget> findAll() {
        List<Budget> budgets = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_ALL_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                budgets.add(mapBudget(resultSet));
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
        return budgets;
    }

    @Override
    public Optional<Budget> findById(String id) {
        return findOne(FIND_BY_ID_SQL, id);
    }

    @Override
    public Optional<Budget> findByYear(int fiscalYear) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_BY_YEAR_SQL)) {
            statement.setInt(1, fiscalYear);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapBudget(resultSet)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException(FIND_FAILED, e);
        }
    }

    @Override
    public String insert(int fiscalYear, BigDecimal totalAmount) {
        Objects.requireNonNull(totalAmount, "totalAmount");
        String id = GeneratedIds.budgetId();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(INSERT_SQL)) {
            statement.setString(1, id);
            statement.setInt(2, fiscalYear);
            statement.setBigDecimal(3, totalAmount);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(SAVE_FAILED, e);
        }
        return id;
    }

    @Override
    public void updateTotal(String id, BigDecimal newTotal) {
        Objects.requireNonNull(newTotal, "newTotal");
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(UPDATE_TOTAL_SQL)) {
            statement.setBigDecimal(1, newTotal);
            statement.setString(2, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(SAVE_FAILED, e);
        }
    }

    @Override
    public BigDecimal committedForYear(int fiscalYear) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(COMMITTED_SQL)) {
            statement.setInt(1, fiscalYear);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return BigDecimal.ZERO;
                }
                BigDecimal committed = resultSet.getBigDecimal(1);
                return committed == null ? BigDecimal.ZERO : committed;
            }
        } catch (SQLException e) {
            throw new DataAccessException(COMMITTED_FAILED, e);
        }
    }

    private Optional<Budget> findOne(String sql, String id) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapBudget(resultSet)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException(FIND_FAILED, e);
        }
    }

    private static Budget mapBudget(ResultSet resultSet) throws SQLException {
        return new Budget(
                resultSet.getString("id"),
                resultSet.getInt("fiscal_year"),
                resultSet.getBigDecimal("total_amount"),
                resultSet.getBigDecimal("spent_amount"));
    }
}
