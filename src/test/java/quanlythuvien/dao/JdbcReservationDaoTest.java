package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.ReservationStatus;
import quanlythuvien.error.LibraryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
    private static final String OLDEST_OPEN_HOLD_SQL =
            "SELECT r.id FROM reservation r "
                    + "WHERE r.status = 'PENDING' AND r.hold_expires_at IS NULL "
                    + "AND EXISTS (SELECT 1 FROM document_copy c "
                    + "WHERE c.document_id = r.document_id "
                    + "AND c.status IN ('AVAILABLE', 'RESERVED')) "
                    + "AND NOT EXISTS (SELECT 1 FROM reservation h "
                    + "WHERE h.document_id = r.document_id AND h.status = 'PENDING' "
                    + "AND h.hold_expires_at IS NOT NULL) "
                    + "AND NOT EXISTS (SELECT 1 FROM reservation e "
                    + "WHERE e.document_id = r.document_id AND e.status = 'PENDING' "
                    + "AND e.hold_expires_at IS NULL "
                    + "AND (e.reservation_date < r.reservation_date "
                    + "OR (e.reservation_date = r.reservation_date AND e.id < r.id)))";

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
    @DisplayName("documentOfReservation reads the document id without locking")
    void documentOfReservation_ReadsDocumentWithoutLock() throws Exception {
        resultSet.sequence("next", true);
        resultSet.result("getString", DOCUMENT_ID);

        Optional<String> document = dao.documentOfReservation(
                connection.proxy(Connection.class), RESERVATION_ID);

        assertThat(document).contains(DOCUMENT_ID);
        assertThat(preparedSql()).containsExactly("SELECT document_id FROM reservation WHERE id = ?");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, RESERVATION_ID);
    }

    @Test
    @DisplayName("lockDocumentsForSweep locks every document with pending holds or reserved copies")
    void lockDocumentsForSweep_LocksDocumentsInOrder() throws Exception {
        resultSet.sequence("next", true, true, false);

        int locked = dao.lockDocumentsForSweep(connection.proxy(Connection.class));

        assertThat(locked).isEqualTo(2);
        assertThat(preparedSql()).containsExactly(
                "SELECT id FROM document_item WHERE id IN ("
                        + "SELECT document_id FROM reservation WHERE status = 'PENDING' "
                        + "UNION SELECT document_id FROM document_copy WHERE status = 'RESERVED'"
                        + ") ORDER BY id FOR UPDATE");
    }

    @Test
    @DisplayName("lockDocument returns the doc_type of the locked document_item row")
    void lockDocument_ReturnsDocType() throws Exception {
        resultSet.sequence("next", true);
        resultSet.result("getString", "EBOOK");

        assertThat(dao.lockDocument(connection.proxy(Connection.class), DOCUMENT_ID))
                .contains("EBOOK");
        assertThat(preparedSql()).containsExactly(
                "SELECT doc_type FROM document_item WHERE id = ? FOR UPDATE");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, DOCUMENT_ID);
    }

    @Test
    @DisplayName("lockDocument returns empty when the title does not exist")
    void lockDocument_WithoutRow_ReturnsEmpty() throws Exception {
        resultSet.sequence("next", false);

        assertThat(dao.lockDocument(connection.proxy(Connection.class), DOCUMENT_ID)).isEmpty();
    }

    @Test
    @DisplayName("lockById maps the reservation row")
    void lockById_MapsReservationRow() throws Exception {
        resultSet.sequence("next", true);
        resultSet.sequence("getString", RESERVATION_ID, READER_ID, DOCUMENT_ID, "PENDING");

        Optional<ReservationDao.ReservationSnapshot> locked =
                dao.lockById(connection.proxy(Connection.class), RESERVATION_ID);

        assertThat(locked).contains(new ReservationDao.ReservationSnapshot(
                RESERVATION_ID, READER_ID, DOCUMENT_ID, ReservationStatus.PENDING));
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
                        + "WHERE document_id = ? AND status = 'AVAILABLE' LOCK IN SHARE MODE");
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
                .contains("c.status IN ('AVAILABLE', 'RESERVED')")
                .contains("NOT EXISTS");
        assertThat(sql.get(1)).isEqualTo(
                "UPDATE reservation SET hold_expires_at = ? "
                        + "WHERE id = ? AND status = 'PENDING' AND hold_expires_at IS NULL");
        assertThat(statement.calls("setObject").get(0)).containsExactly(1, HOLD_UNTIL);
        assertThat(statement.calls("setString").get(0)).containsExactly(2, "R1");
        assertThat(statement.calls("setString").get(1)).containsExactly(2, "R2");
    }

    @Test
    @DisplayName("assignHolds never gives a document a second live hold")
    void assignHolds_SkipsDocumentWithAnActiveHold() throws Exception {
        resultSet.sequence("next", false);

        int assigned = dao.assignHolds(connection.proxy(Connection.class), HOLD_UNTIL);

        assertThat(assigned).isZero();
        assertThat(preparedSql().get(0)).isEqualTo(OLDEST_OPEN_HOLD_SQL);
        assertThat(statement.count("executeUpdate")).isZero();
        assertThat(OLDEST_OPEN_HOLD_SQL)
                .contains("NOT EXISTS (SELECT 1 FROM reservation h "
                        + "WHERE h.document_id = r.document_id AND h.status = 'PENDING' "
                        + "AND h.hold_expires_at IS NOT NULL)");
    }

    @Test
    @DisplayName("releaseReservedCopies releases reserved copies beyond the pending queue")
    void releaseReservedCopies_ReleasesOnlyExcessReservedCopies() throws Exception {
        resultSet.sequence("next", true, true, true, false);
        resultSet.result("getInt", 1);
        resultSet.sequence("getString", "C1", "C2");
        statement.result("executeUpdate", 1);

        int released = dao.releaseReservedCopies(connection.proxy(Connection.class), DOCUMENT_ID);

        assertThat(released).isEqualTo(1);
        assertThat(preparedSql()).containsExactly(
                "SELECT COUNT(*) FROM reservation "
                        + "WHERE document_id = ? AND status = 'PENDING' LOCK IN SHARE MODE",
                "SELECT id FROM document_copy WHERE document_id = ? AND status = 'RESERVED' "
                        + "ORDER BY id FOR UPDATE",
                "UPDATE document_copy SET status = 'AVAILABLE' "
                        + "WHERE id = ? AND status = 'RESERVED'");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, DOCUMENT_ID);
        assertThat(statement.calls("setString").get(1)).containsExactly(1, DOCUMENT_ID);
        assertThat(statement.calls("setString").get(2)).containsExactly(1, "C2");
    }

    @Test
    @DisplayName("releaseReservedCopies releases nothing when reserved fits the pending queue")
    void releaseReservedCopies_WhenNotExcess_DoesNothing() throws Exception {
        resultSet.sequence("next", true, true, false);
        resultSet.result("getInt", 2);
        resultSet.result("getString", "C1");

        int released = dao.releaseReservedCopies(connection.proxy(Connection.class), DOCUMENT_ID);

        assertThat(released).isZero();
        assertThat(statement.count("executeUpdate")).isZero();
    }

    @Test
    @DisplayName("releaseExcessReservedCopies sweeps every document holding reserved copies")
    void releaseExcessReservedCopies_SweepsReservedDocuments() throws Exception {
        resultSet.sequence("next", true, false, true, true, false);
        resultSet.result("getInt", 0);
        resultSet.sequence("getString", DOCUMENT_ID, "C1");
        statement.result("executeUpdate", 1);

        int released = dao.releaseExcessReservedCopies(connection.proxy(Connection.class));

        assertThat(released).isEqualTo(1);
        assertThat(preparedSql().get(0)).isEqualTo(
                "SELECT DISTINCT document_id FROM document_copy WHERE status = 'RESERVED' "
                        + "ORDER BY document_id");
        assertThat(statement.calls("setString").get(2)).containsExactly(1, "C1");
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

    @Test
    @DisplayName("committing work commits once and restores auto-commit")
    void inTransaction_CommitsAndRestoresAutoCommit() {
        String result = dao.inTransaction(work -> "ok");

        assertThat(result).isEqualTo("ok");
        assertThat(connection.calls("setAutoCommit")).hasSize(2);
        assertThat(connection.calls("setAutoCommit").get(0)).containsExactly(false);
        assertThat(connection.calls("setAutoCommit").get(1)).containsExactly(true);
        assertThat(connection.count("commit")).isEqualTo(1);
        assertThat(connection.count("rollback")).isZero();
    }

    @Test
    @DisplayName("a SQL failure rolls back and still restores auto-commit")
    void inTransaction_OnSqlFailure_RollsBackAndRestoresAutoCommit() {
        SQLException failure = new SQLException("boom");

        assertThatThrownBy(() -> dao.inTransaction(work -> {
            throw failure;
        }))
                .isInstanceOf(DataAccessException.class)
                .hasCause(failure);

        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.count("commit")).isZero();
        assertThat(connection.calls("setAutoCommit").get(1)).containsExactly(true);
    }

    @Test
    @DisplayName("a failing commit rolls back and still restores auto-commit")
    void inTransaction_WhenCommitFails_RollsBackAndRestoresAutoCommit() {
        SQLException failure = new SQLException("commit boom");
        connection.failWith("commit", failure);

        assertThatThrownBy(() -> dao.inTransaction(work -> "ok"))
                .isInstanceOf(DataAccessException.class)
                .hasCause(failure);

        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.calls("setAutoCommit").get(1)).containsExactly(true);
    }

    @Test
    @DisplayName("a service rejection rolls back and is rethrown unchanged")
    void inTransaction_OnLibraryException_RollsBackAndRethrows() {
        LibraryException rejection = new LibraryException("Tài liệu điện tử không có bản sao để đặt trước");

        assertThatThrownBy(() -> dao.inTransaction(work -> {
            throw rejection;
        })).isSameAs(rejection);

        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.count("commit")).isZero();
        assertThat(connection.calls("setAutoCommit").get(1)).containsExactly(true);
    }

    private List<String> preparedSql() {
        return connection.calls("prepareStatement").stream()
                .map(arguments -> (String) arguments[0])
                .toList();
    }
}
