package quanlythuvien.dao;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import quanlythuvien.service.AuditService;
import quanlythuvien.service.ClockProvider;
import quanlythuvien.service.FineService;
import quanlythuvien.service.LibraryException;
import quanlythuvien.service.LoanService;
import quanlythuvien.service.QrTokenService;
import quanlythuvien.service.ReaderService;
import quanlythuvien.service.ReservationService;
import quanlythuvien.service.fine.PerDayFineStrategy;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Real-database proof of the 72-hour hold sweep and the ebook guard
 * (R27/R29/R30/R31).
 * <p>
 * Runs only when {@code DB_IT_URL} is set. All rows carry an {@code ITR}
 * identifier and are removed around each test, so demo data is untouched.
 * </p>
 */
@Tag("integration")
@DisplayName("ReservationDaoIT - hold het han va chan dat truoc ebook tren DB that")
class ReservationDaoIT {

    private static final String POLICY_ID = "ITRP14";
    private static final String ZONE_ID = "ITRZ1";
    private static final String SHELF_ID = "ITRS1";
    private static final String SLOT_ID = "ITRSL1";
    private static final String BOOK_ID = "ITRBDOC1";
    private static final String EBOOK_ID = "ITREDOC1";
    private static final String COPY_ID = "ITRCP1";
    private static final String READER_ONE = "ITRR1";
    private static final String READER_TWO = "ITRR2";
    private static final String LIBRARIAN = "ITRLIB1";
    private static final String HELD_RESERVATION = "ITRRES1";
    private static final String NEXT_RESERVATION = "ITRRES2";
    private static final String TOKEN = "ITRTOKEN2";
    private static final String READER_USER_ONE = "itrreader1";
    private static final String READER_USER_TWO = "itrreader2";
    private static final String LIB_USER = "itrlibrarian";
    private static final String CARD_ONE = "ITRCARD1";
    private static final String CARD_TWO = "ITRCARD2";
    private static final String BARCODE = "ITR-BC-1";
    private static final int LOAN_DAYS = 14;
    private static final int QUOTA = 3;
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 12);
    private static final Clock FIXED_CLOCK =
            Clock.fixed(TODAY.atTime(9, 0).atZone(ZONE).toInstant(), ZONE);

    private static HikariDataSource dataSource;
    private ReservationService reservations;
    private LoanService loans;

    @BeforeAll
    static void openPool() {
        String url = System.getenv("DB_IT_URL");
        assumeTrue(url != null && !url.isBlank(),
                "DB_IT_URL is not set, skipping the real-database test");
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(System.getenv().getOrDefault("DB_IT_USER", "root"));
        config.setPassword(System.getenv().getOrDefault("DB_IT_PASSWORD", ""));
        config.setMaximumPoolSize(8);
        dataSource = new HikariDataSource(config);
    }

    @BeforeEach
    void seed() throws Exception {
        clean();
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "INSERT IGNORE INTO loan_policy (id, name, loan_days, max_renewals) "
                            + "VALUES (?, 'IT reservation policy', ?, 0)",
                    POLICY_ID, LOAN_DAYS);
            execute(connection, "INSERT IGNORE INTO zone (id, name, loan_policy_id, is_hold_area) "
                            + "VALUES (?, 'IT reservation zone', ?, FALSE)",
                    ZONE_ID, POLICY_ID);
            execute(connection, "INSERT IGNORE INTO shelf (id, zone_id, code, name) "
                            + "VALUES (?, ?, 'ITK', 'IT reservation shelf')",
                    SHELF_ID, ZONE_ID);
            execute(connection, "INSERT IGNORE INTO slot (id, shelf_id, row_code, code, capacity) "
                            + "VALUES (?, ?, 'ITD', 'ITO', 5)",
                    SLOT_ID, SHELF_ID);
            execute(connection, "INSERT IGNORE INTO document_item "
                            + "(id, doc_type, title, price, loan_policy_id) VALUES "
                            + "(?, 'BOOK', 'IT reservation book', 100000.00, ?), "
                            + "(?, 'EBOOK', 'IT reservation ebook', 50000.00, ?)",
                    BOOK_ID, POLICY_ID, EBOOK_ID, POLICY_ID);
            execute(connection, "INSERT IGNORE INTO document_copy "
                            + "(id, barcode, document_id, slot_id, status) "
                            + "VALUES (?, ?, ?, ?, 'AVAILABLE')",
                    COPY_ID, BARCODE, BOOK_ID, SLOT_ID);
            insertReader(connection, READER_ONE, READER_USER_ONE, CARD_ONE, "IT Reservation One");
            insertReader(connection, READER_TWO, READER_USER_TWO, CARD_TWO, "IT Reservation Two");
            execute(connection, "INSERT IGNORE INTO person "
                            + "(id, person_type, `role`, username, password_hash, full_name) "
                            + "VALUES (?, 'LIBRARIAN', 'LIBRARIAN', ?, 'x', 'IT Reservation Librarian')",
                    LIBRARIAN, LIB_USER);
        }
        reservations = new ReservationService(new JdbcReservationDao(dataSource::getConnection),
                ClockProvider.of(FIXED_CLOCK));
        loans = newLoanService();
    }

    @AfterEach
    void cleanUp() throws Exception {
        clean();
    }

    @Test
    @DisplayName("dat truoc tren tai lieu dien tu bi tu choi, khong tao dong nao")
    void place_OnEbook_IsRejected() throws Exception {
        assertThatThrownBy(() -> reservations.place(READER_ONE, EBOOK_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("điện tử");

        try (Connection connection = dataSource.getConnection()) {
            assertThat(reservationCount(connection, EBOOK_ID)).isZero();
        }
    }

    @Test
    @DisplayName("hold het han thanh EXPIRED va nguoi ke tiep nhan duoc ban sao")
    void expiredHold_ExpiresAndNextReaderGetsTheCopy() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "INSERT INTO reservation "
                            + "(id, reader_id, document_id, reservation_date, hold_expires_at, status) "
                            + "VALUES (?, ?, ?, DATE_SUB(NOW(), INTERVAL 2 HOUR), "
                            + "DATE_SUB(NOW(), INTERVAL 1 HOUR), 'PENDING')",
                    HELD_RESERVATION, READER_ONE, BOOK_ID);
            execute(connection, "INSERT INTO reservation "
                            + "(id, reader_id, document_id, reservation_date, hold_expires_at, status) "
                            + "VALUES (?, ?, ?, DATE_SUB(NOW(), INTERVAL 1 HOUR), NULL, 'PENDING')",
                    NEXT_RESERVATION, READER_TWO, BOOK_ID);
        }

        assumeTrue(foreignReservationCount() == 0,
                "dev DB has real reservations; skipping the global hold sweep");

        reservations.expireHolds();

        try (Connection connection = dataSource.getConnection()) {
            assertThat(reservationStatus(connection, HELD_RESERVATION)).isEqualTo("EXPIRED");
            assertThat(reservationStatus(connection, NEXT_RESERVATION)).isEqualTo("PENDING");
            assertThat(holdOf(connection, NEXT_RESERVATION)).isNotNull();
            assertThat(copyStatus(connection)).isEqualTo("AVAILABLE");
        }

        insertToken(READER_TWO, COPY_ID, TOKEN);
        loans.checkout(READER_TWO, COPY_ID, TOKEN, LIBRARIAN);

        try (Connection connection = dataSource.getConnection()) {
            assertThat(reservationStatus(connection, NEXT_RESERVATION)).isEqualTo("FULFILLED");
            assertThat(copyStatus(connection)).isEqualTo("ON_LOAN");
        }
    }

    private static LoanService newLoanService() {
        ConnectionProvider provider = dataSource::getConnection;
        ClockProvider clock = ClockProvider.of(FIXED_CLOCK);
        ReaderService readers = new ReaderService(new JdbcPersonDao(provider),
                new JdbcReaderDao(provider), clock);
        LoanDao loanDao = new JdbcLoanDao(provider, new JdbcReservationDao(provider));
        FineService fines = new FineService(new JdbcFineDao(provider),
                new PerDayFineStrategy(), clock, new AuditService(new JdbcAuditDao()));
        return new LoanService(new QrTokenService(), readers, loanDao, clock, fines);
    }

    private static void insertReader(Connection connection, String id, String username,
                                     String card, String fullName) throws SQLException {
        execute(connection, "INSERT IGNORE INTO person "
                        + "(id, person_type, `role`, username, password_hash, full_name) "
                        + "VALUES (?, 'READER', 'READER', ?, 'x', ?)",
                id, username, fullName);
        execute(connection, "INSERT IGNORE INTO reader_detail "
                        + "(person_id, card_number, reader_type, membership_date, active, "
                        + "max_books_allowed) VALUES (?, ?, 'STUDENT', ?, TRUE, ?)",
                id, card, TODAY.minusYears(1), QUOTA);
    }

    private static void insertToken(String readerId, String copyId, String rawToken)
            throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "INSERT INTO qr_token "
                            + "(token_hash, person_id, purpose, copy_id, expires_at) "
                            + "VALUES (?, ?, 'CHECKOUT', ?, ?)",
                    sha256(rawToken), readerId, copyId,
                    Timestamp.valueOf(LocalDateTime.now().plusMinutes(30)));
        }
    }

    private static void clean() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "DELETE FROM fine_record WHERE loan_id IN "
                    + "(SELECT id FROM loan WHERE copy_id = ?)", COPY_ID);
            execute(connection, "DELETE FROM notification_log WHERE target_person_id IN (?, ?)",
                    READER_ONE, READER_TWO);
            execute(connection, "DELETE FROM qr_token WHERE person_id IN (?, ?)",
                    READER_ONE, READER_TWO);
            execute(connection, "DELETE FROM loan WHERE copy_id = ?", COPY_ID);
            execute(connection, "DELETE FROM reservation WHERE reader_id IN (?, ?)",
                    READER_ONE, READER_TWO);
            execute(connection, "DELETE FROM document_copy WHERE document_id IN (?, ?)",
                    BOOK_ID, EBOOK_ID);
            execute(connection, "DELETE FROM document_item WHERE id IN (?, ?)", BOOK_ID, EBOOK_ID);
            execute(connection, "DELETE FROM person WHERE id IN (?, ?, ?)",
                    READER_ONE, READER_TWO, LIBRARIAN);
            execute(connection, "DELETE FROM slot WHERE id = ?", SLOT_ID);
            execute(connection, "DELETE FROM shelf WHERE id = ?", SHELF_ID);
            execute(connection, "DELETE FROM zone WHERE id = ?", ZONE_ID);
            execute(connection, "DELETE FROM loan_policy WHERE id = ?", POLICY_ID);
        }
    }

    private static int foreignReservationCount() throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM reservation WHERE reader_id NOT IN (?, ?)")) {
            statement.setString(1, READER_ONE);
            statement.setString(2, READER_TWO);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                return resultSet.getInt(1);
            }
        }
    }

    private static int reservationCount(Connection connection, String documentId)
            throws SQLException {
        return singleInt(connection,
                "SELECT COUNT(*) FROM reservation WHERE document_id = ?", documentId);
    }

    private static String reservationStatus(Connection connection, String reservationId)
            throws SQLException {
        return singleString(connection,
                "SELECT status FROM reservation WHERE id = ?", reservationId);
    }

    private static Timestamp holdOf(Connection connection, String reservationId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT hold_expires_at FROM reservation WHERE id = ?")) {
            statement.setString(1, reservationId);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                return resultSet.getTimestamp(1);
            }
        }
    }

    private static String copyStatus(Connection connection) throws SQLException {
        return singleString(connection, "SELECT status FROM document_copy WHERE id = ?", COPY_ID);
    }

    private static int singleInt(Connection connection, String sql, String value)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, value);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                return resultSet.getInt(1);
            }
        }
    }

    private static String singleString(Connection connection, String sql, String value)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, value);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                return resultSet.getString(1);
            }
        }
    }

    private static String sha256(String raw) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(raw.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte value : digest) {
            hex.append(String.format("%02x", value));
        }
        return hex.toString();
    }

    private static void execute(Connection connection, String sql, Object... parameters)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < parameters.length; index++) {
                statement.setObject(index + 1, parameters[index]);
            }
            statement.executeUpdate();
        }
    }

    @AfterAll
    static void closePool() {
        if (dataSource != null) {
            dataSource.close();
        }
    }
}
