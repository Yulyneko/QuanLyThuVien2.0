package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.ReservationStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * JDBC wiring for the reservation queue: the clock-guarded pending lookup, the
 * row lock, the 72-hour hold assignment and the expiry sweep.
 */
@DisplayName("JdbcReservationDao - pending lookup, locks, hold assignment and expiry")
class JdbcReservationDaoTest {

    private static final String READER_ID = "PSN1";
    private static final String DOCUMENT_ID = "DOC1";
    private static final String RESERVATION_ID = "R00000001";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 6, 12, 0);
    private static final LocalDateTime HOLD_UNTIL = NOW.plusHours(72);

    private FakeJdbc connection;
    private FakeJdbc statement;
    private FakeJdbc resultSet;
    private JdbcReservationDao dao;

    @BeforeEach
    void setUp() {
        connection = FakeJdbc.create();
        statement = FakeJdbc.create();
        resultSet = FakeJdbc.create();
        connection.on("prepareStatement", args -> statement.proxy(PreparedStatement.class));
        statement.on("executeQuery", args -> resultSet.proxy(ResultSet.class));
        dao = new JdbcReservationDao(() -> connection.proxy(Connection.class));
    }

    @Test
    @DisplayName("findPendingId filters expired holds and binds the caller clock")
    void findPendingId_FiltersExpiredHoldsAndBindsClock() throws Exception {
        resultSet.sequence("next", false);

        Optional<String> found = dao.findPendingId(
                connection.proxy(Connection.class), DOCUMENT_ID, READER_ID, NOW);

        assertThat(found).isEmpty();
        assertThat(preparedSql()).containsExactly(
                "SELECT id FROM reservation "
                        + "WHERE document_id = ? AND reader_id = ? AND status = 'PENDING' "
                        + "AND hold_expires_at IS NOT NULL AND hold_expires_at > ? "
                        + "ORDER BY reservation_date LIMIT 1 FOR UPDATE");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, DOCUMENT_ID);
        assertThat(statement.calls("setString").get(1)).containsExactly(2, READER_ID);
        assertThat(statement.calls("setObject").get(0)).containsExactly(3, NOW);
    }

    @Test
    @DisplayName("lockDocument locks the document_item row")
    void lockDocument_LocksDocumentItemRow() throws Exception {
        resultSet.sequence("next", true);
        resultSet.result("getString", DOCUMENT_ID);

        assertThat(dao.lockDocument(connection.proxy(Connection.class), DOCUMENT_ID))
                .contains(DOCUMENT_ID);
        assertThat(preparedSql()).containsExactly(
                "SELECT id FROM document_item WHERE id = ? FOR UPDATE");
    }

    @Test
    @DisplayName("lockById maps the reservation row")
    void lockById_MapsReservationRow() throws Exception {
        resultSet.sequence("next", true);
        resultSet.sequence("getString", RESERVATION_ID, READER_ID, "PENDING");

        Optional<ReservationDao.ReservationSnapshot> locked =
                dao.lockById(connection.proxy(Connection.class), RESERVATION_ID);

        assertThat(locked).contains(new ReservationDao.ReservationSnapshot(
                RESERVATION_ID, READER_ID, ReservationStatus.PENDING));
    }

    @Test
    @DisplayName("countAvailableCopies counts only AVAILABLE copies of the document")
    void countAvailableCopies_CountsAvailableCopies() throws Exception {
        resultSet.sequence("next", true);
        resultSet.result("getInt", 3);

        int available = dao.countAvailableCopies(connection.proxy(Connection.class), DOCUMENT_ID);

        assertThat(available).isEqualTo(3);
        assertThat(preparedSql()).containsExactly(
                "SELECT COUNT(*) FROM document_copy "
                        + "WHERE document_id = ? AND status = 'AVAILABLE'");
    }

    @Test
    @DisplayName("expireDue sets EXPIRED for holds past the clock")
    void expireDue_ExpiresDueHolds() throws Exception {
        statement.result("executeUpdate", 2);

        int expired = dao.expireDue(connection.proxy(Connection.class), NOW);

        assertThat(expired).isEqualTo(2);
        assertThat(preparedSql()).containsExactly(
                "UPDATE reservation SET status = 'EXPIRED' WHERE status = 'PENDING' "
                        + "AND hold_expires_at IS NOT NULL AND hold_expires_at <= ?");
        assertThat(statement.calls("setObject").get(0)).containsExactly(1, NOW);
    }

    @Test
    @DisplayName("assignHolds gives the oldest NULL hold of each document 72 hours")
    void assignHolds_AssignsOldestHoldPerDocument() throws Exception {
        resultSet.sequence("next", true, true, false);
        resultSet.sequence("getString", "R1", "R2");
        statement.result("executeUpdate", 1);

        int assigned = dao.assignHolds(connection.proxy(Connection.class), HOLD_UNTIL);

        assertThat(assigned).isEqualTo(2);
        List<String> sql = preparedSql();
        assertThat(sql.get(0)).contains("hold_expires_at IS NULL")
                .contains("c.status = 'AVAILABLE'")
                .contains("NOT EXISTS");
        assertThat(sql.get(1)).isEqualTo(
                "UPDATE reservation SET hold_expires_at = ? "
                        + "WHERE id = ? AND hold_expires_at IS NULL");
        assertThat(statement.calls("setObject").get(0)).containsExactly(1, HOLD_UNTIL);
        assertThat(statement.calls("setString").get(0)).containsExactly(2, "R1");
        assertThat(statement.calls("setString").get(1)).containsExactly(2, "R2");
    }

    @Test
    @DisplayName("expireProcedure calls the schema procedure by name")
    void expireProcedure_CallsStoredProcedure() throws Exception {
        dao.expireProcedure(connection.proxy(Connection.class));

        assertThat(preparedSql()).containsExactly("CALL sp_expire_reservation_holds()");
        assertThat(statement.count("execute")).isEqualTo(1);
        assertThat(statement.count("executeQuery")).isZero();
    }

    @Test
    @DisplayName("insert generates a reservation id and leaves the hold unset")
    void insert_LeavesHoldUnset() throws Exception {
        String id = dao.insert(connection.proxy(Connection.class), READER_ID, DOCUMENT_ID, NOW);

        assertThat(id).startsWith("R").hasSize(9);
        assertThat(preparedSql()).containsExactly(
                "INSERT INTO reservation "
                        + "(id, reader_id, document_id, reservation_date, hold_expires_at, status) "
                        + "VALUES (?, ?, ?, ?, NULL, 'PENDING')");
        assertThat(statement.calls("setObject").get(0)).containsExactly(4, NOW);
    }

    private List<String> preparedSql() {
        return connection.calls("prepareStatement").stream()
                .map(arguments -> (String) arguments[0])
                .toList();
    }
}
