package quanlythuvien.dao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC store for {@code reader_code}: one persistent 8-character code per
 * reader, replaceable once per calendar day.
 */
public final class JdbcReaderCodeDao implements ReaderCodeDao {

    private static final Logger log = LoggerFactory.getLogger(JdbcReaderCodeDao.class);

    private static final String READ_FAILED = "Không đọc được mã độc giả";
    private static final String WRITE_FAILED = "Không lưu được mã độc giả";

    private static final String CODE_OF =
            "SELECT code FROM reader_code WHERE person_id = ?";
    private static final String PERSON_OF =
            "SELECT person_id FROM reader_code WHERE code = ?";
    private static final String CHANGED_ON =
            "SELECT changed_on FROM reader_code WHERE person_id = ?";
    private static final String INSERT =
            "INSERT INTO reader_code (person_id, code, changed_on) VALUES (?, ?, NULL)";
    private static final String UPDATE_CODE =
            "UPDATE reader_code SET code = ?, changed_on = ? "
                    + "WHERE person_id = ? AND (changed_on IS NULL OR changed_on < ?)";

    private final ConnectionProvider connectionProvider;

    /**
     * Creates the DAO.
     *
     * @param connectionProvider source of pooled connections
     */
    public JdbcReaderCodeDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public Optional<String> codeOf(String personId) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(CODE_OF)) {
            statement.setString(1, personId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? Optional.of(resultSet.getString("code"))
                        : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
    }

    @Override
    public Optional<String> personOf(String code) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(PERSON_OF)) {
            statement.setString(1, code);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? Optional.of(resultSet.getString("person_id"))
                        : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
    }

    @Override
    public Optional<LocalDate> changedOn(String personId) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(CHANGED_ON)) {
            statement.setString(1, personId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                LocalDate changed = resultSet.getObject("changed_on", LocalDate.class);
                return Optional.ofNullable(changed);
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
    }

    @Override
    public boolean insert(String personId, String code) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(INSERT)) {
            statement.setString(1, personId);
            statement.setString(2, code);
            return statement.executeUpdate() == 1;
        } catch (SQLIntegrityConstraintViolationException e) {
            log.debug("Reader code unavailable for {}: {}", personId, e.getMessage());
            return false;
        } catch (SQLException e) {
            throw new DataAccessException(WRITE_FAILED, e);
        }
    }

    @Override
    public boolean updateCode(String personId, String code, LocalDate changedOn) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(UPDATE_CODE)) {
            statement.setString(1, code);
            if (changedOn == null) {
                statement.setNull(2, Types.DATE);
            } else {
                statement.setObject(2, changedOn);
            }
            statement.setString(3, personId);
            statement.setObject(4, changedOn);
            return statement.executeUpdate() == 1;
        } catch (SQLIntegrityConstraintViolationException e) {
            log.debug("Reader code collision for {}: {}", personId, e.getMessage());
            return false;
        } catch (SQLException e) {
            throw new DataAccessException(WRITE_FAILED, e);
        }
    }
}
