package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.ReservationStatus;
import quanlythuvien.model.ReservationSummary;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * JDBC wiring tests for the desk reservation lock and handover copy lookup.
 */
@DisplayName("JdbcDeskDao - reservation lock, handover copy and pending reservations")
class JdbcDeskDaoTest {

    private static final String READER_ID = "PSN1";
    private static final LocalDateTime REQUESTED_AT = LocalDateTime.of(2026, 12, 6, 12, 0);

    private FakeJdbc connection;
    private FakeJdbc statement;
    private FakeJdbc resultSet;
    private JdbcDeskDao dao;

    @BeforeEach
    void setUp() {
        connection = FakeJdbc.create();
        statement = FakeJdbc.create();
        resultSet = FakeJdbc.create();
        connection.on("prepareStatement", args -> statement.proxy(PreparedStatement.class));
        statement.on("executeQuery", args -> resultSet.proxy(ResultSet.class));
        dao = new JdbcDeskDao(() -> connection.proxy(Connection.class),
                new JdbcReservationDao(() -> connection.proxy(Connection.class)));
    }

    @Test
    @DisplayName("documentOfReservation reads the document without locking the reservation")
    void documentOfReservation_ReadsDocumentWithoutLock() throws Exception {
        resultSet.sequence("next", true);
        resultSet.result("getString", "DOC1");

        Optional<String> document = dao.documentOfReservation(
                connection.proxy(Connection.class), "R00000001");

        assertThat(document).contains("DOC1");
        assertThat(preparedSql()).containsExactly("SELECT document_id FROM reservation WHERE id = ?");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, "R00000001");
    }

    @Test
    @DisplayName("lockReservation reads the reservation with its hold deadline")
    void lockReservation_ReadsRowForUpdate() throws Exception {
        resultSet.sequence("next", true);
        resultSet.sequence("getString", "R00000001", READER_ID, "DOC1", "PENDING");
        resultSet.result("getObject", REQUESTED_AT);

        Optional<DeskDao.ReservedReservation> reservation =
                dao.lockReservation(connection.proxy(Connection.class), "R00000001");

        assertThat(reservation).isPresent();
        assertThat(reservation.get().status()).isEqualTo(ReservationStatus.PENDING);
        assertThat(reservation.get().holdExpiresAt()).isEqualTo(REQUESTED_AT);
        assertThat(preparedSql()).containsExactly(
                "SELECT id, reader_id, document_id, status, hold_expires_at "
                        + "FROM reservation WHERE id = ? FOR UPDATE");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, "R00000001");
    }

    @Test
    @DisplayName("earliestPendingReservation locks the oldest PENDING row by date then id")
    void earliestPendingReservation_ReadsOldestPendingForUpdate() throws Exception {
        resultSet.sequence("next", true);
        resultSet.result("getString", "R00000001");

        Optional<String> earliest =
                dao.earliestPendingReservation(connection.proxy(Connection.class), "DOC1");

        assertThat(earliest).contains("R00000001");
        assertThat(preparedSql()).containsExactly(
                "SELECT id FROM reservation WHERE document_id = ? AND status = 'PENDING' "
                        + "ORDER BY reservation_date, id LIMIT 1 FOR UPDATE");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, "DOC1");
    }

    @Test
    @DisplayName("findCopyForHandover prefers the held copy when the reader has a hold")
    void findCopyForHandover_PrefersReservedCopyForHolder() throws Exception {
        resultSet.sequence("next", true);
        resultSet.result("getString", "CP-RESERVED");

        Optional<String> copy = dao.findCopyForHandover(
                connection.proxy(Connection.class), "DOC1", true);

        assertThat(copy).contains("CP-RESERVED");
        assertThat(preparedSql()).singleElement().satisfies(sql -> {
            assertThat(sql).contains("status = 'RESERVED'");
            assertThat(sql).endsWith("FOR UPDATE");
        });
    }

    @Test
    @DisplayName("findCopyForHandover falls back to a free copy when no copy is held")
    void findCopyForHandover_FallsBackToAvailable() throws Exception {
        resultSet.sequence("next", false, true);
        resultSet.result("getString", "CP-FREE");

        Optional<String> copy = dao.findCopyForHandover(
                connection.proxy(Connection.class), "DOC1", true);

        assertThat(copy).contains("CP-FREE");
        assertThat(preparedSql()).hasSize(2);
        assertThat(preparedSql().get(1))
                .contains("status = 'AVAILABLE'")
                .endsWith("FOR UPDATE");
    }

    @Test
    @DisplayName("findCopyForHandover for a queue reservation only reads AVAILABLE copies")
    void findCopyForHandover_QueueReaderOnlyGetsAvailableCopy() throws Exception {
        resultSet.sequence("next", true);
        resultSet.result("getString", "CP-FREE");

        Optional<String> copy = dao.findCopyForHandover(
                connection.proxy(Connection.class), "DOC1", false);

        assertThat(copy).contains("CP-FREE");
        assertThat(preparedSql()).singleElement().satisfies(sql -> {
            assertThat(sql).contains("status = 'AVAILABLE'").endsWith("FOR UPDATE");
            assertThat(sql).doesNotContain("RESERVED");
        });
    }

    @Test
    @DisplayName("pendingReservations keeps only PENDING rows ordered oldest first")
    void pendingReservations_FiltersAndSortsOldestFirst() {
        ReservationDao reservationDao = mock(ReservationDao.class);
        JdbcDeskDao deskDao = new JdbcDeskDao(() -> connection.proxy(Connection.class),
                reservationDao);
        ReservationSummary newer = reservation("R2", REQUESTED_AT);
        ReservationSummary fulfilled = new ReservationSummary("R3", READER_ID, "A", "C",
                "DOC2", "T", REQUESTED_AT, null, ReservationStatus.FULFILLED);
        ReservationSummary older = reservation("R1", REQUESTED_AT.minusDays(2));
        when(reservationDao.byReader(READER_ID)).thenReturn(List.of(newer, fulfilled, older));

        List<ReservationSummary> pending = deskDao.pendingReservations(READER_ID);

        assertThat(pending).extracting(ReservationSummary::reservationId)
                .containsExactly("R1", "R2");
    }

    private static ReservationSummary reservation(String id, LocalDateTime date) {
        return new ReservationSummary(id, READER_ID, "Nguyen Van A", "CARD-001",
                "DOC1", "Dac nhan tam", date, null, ReservationStatus.PENDING);
    }

    private List<String> preparedSql() {
        return connection.calls("prepareStatement").stream()
                .map(arguments -> (String) arguments[0])
                .toList();
    }
}
