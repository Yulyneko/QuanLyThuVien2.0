package quanlythuvien.dao;

import quanlythuvien.model.OptionRef;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * JDBC implementation of {@link ReferenceDao}.
 */
public final class JdbcReferenceDao implements ReferenceDao {

    private static final String SELECT_PUBLISHERS =
            "SELECT id, name FROM publisher ORDER BY name";

    private static final String SELECT_LOAN_POLICIES =
            "SELECT id, name FROM loan_policy ORDER BY name";

    private static final String SELECT_AUTHORS =
            "SELECT id, full_name AS name FROM author ORDER BY full_name";

    private final ConnectionProvider connectionProvider;

    /**
     * Creates the DAO.
     *
     * @param connectionProvider source of pooled connections
     */
    public JdbcReferenceDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public List<OptionRef> publishers() {
        return readOptions(SELECT_PUBLISHERS, "Không đọc được danh sách nhà xuất bản");
    }

    @Override
    public List<OptionRef> loanPolicies() {
        return readOptions(SELECT_LOAN_POLICIES, "Không đọc được danh sách chính sách mượn");
    }

    @Override
    public List<OptionRef> authors() {
        return readOptions(SELECT_AUTHORS, "Không đọc được danh sách tác giả");
    }

    private List<OptionRef> readOptions(String sql, String failureMessage) {
        List<OptionRef> options = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                options.add(new OptionRef(resultSet.getString("id"), resultSet.getString("name")));
            }
        } catch (SQLException e) {
            throw new DataAccessException(failureMessage, e);
        }
        return options;
    }
}
