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
import quanlythuvien.service.fine.PerDayFineStrategy;

import java.math.BigDecimal;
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
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Real-database proof of checkout serialisation, single-use QR tokens and the
 * overdue fine produced by the inspection (R24/R25/R34).
 * <p>
 * Runs only when {@code DB_IT_URL} is set. Every row uses an {@code ITL}
 * identifier and is removed before and after each test, so the demo rows
 * {@code LIB1/DOC1/CP1/CP2} are never touched.
 * </p>
 */
@Tag("integration")
@DisplayName("LoanDaoIT - muon dong thoi, QR dung mot lan, phat tre tren DB that")
class LoanDaoIT {

    private static final String POLICY_ID = "ITLP14";
    private static final String ZONE_ID = "ITLZ1";
    private static final String SHELF_ID = "ITLS1";
    private static final String SLOT_ID = "ITLSL1";
    private static final String DOCUMENT_ID = "ITLDOC1";
    private static final String COPY_ONE = "ITLCP1";
    private static final String COPY_TWO = "ITLCP2";
    private static final String READER_ONE = "ITLR1";
    private static final String READER_TWO = "ITLR2";
    private static final String LIBRARIAN = "ITLLIB1";
    private static final String SEED_LOAN = "ITLLOAN1";
    private static final String TOKEN_ONE = "ITLTOKEN1";
    private static final String TOKEN_TWO = "ITLTOKEN2";
    private static final String READER_USER_ONE = "itlreader1";
    private static final String READER_USER_TWO = "itlreader2";
    private static final String LIB_USER = "itllibrarian";
    private static final String CARD_ONE = "ITLCARD1";
    private static final String CARD_TWO = "ITLCARD2";
    private static final String BARCODE_ONE = "ITL-BC-1";
    private static final String BARCODE_TWO = "ITL-BC-2";
    private static final String READER_TYPE = "STUDENT";
    private static final int LOAN_DAYS = 14;
    private static final int QUOTA = 3;
    private static final int SLOT_CAPACITY = 5;
    private static final int LATE_DAYS = 5;
    private static final BigDecimal PRICE = new BigDecimal("200000.00");
    private static final BigDecimal EXPECTED_FINE = new BigDecimal("5000.00");
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 12);
    private static final Clock FIXED_CLOCK =
            Clock.fixed(TODAY.atTime(9, 0).atZone(ZONE).toInstant(), ZONE);

    private static HikariDataSource dataSource;
    private LoanService service;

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
                            + "VALUES (?, 'IT loan 14', ?, 1)",
                    POLICY_ID, LOAN_DAYS);
            execute(connection, "INSERT IGNORE INTO zone (id, name, loan_policy_id, is_hold_area) "
                            + "VALUES (?, 'IT zone', ?, FALSE)",
                    ZONE_ID, POLICY_ID);
            execute(connection, "INSERT IGNORE INTO shelf (id, zone_id, code, name) "
                            + "VALUES (?, ?, 'ITK', 'IT shelf')",
                    SHELF_ID, ZONE_ID);
            execute(connection, "INSERT IGNORE INTO slot (id, shelf_id, row_code, code, capacity) "
                            + "VALUES (?, ?, 'ITD', 'ITO', ?)",
                    SLOT_ID, SHELF_ID, SLOT_CAPACITY);
            execute(connection, "INSERT IGNORE INTO document_item "
                            + "(id, doc_type, title, price, loan_policy_id) "
                            + "VALUES (?, 'BOOK', 'IT loan book', ?, ?)",
                    DOCUMENT_ID, PRICE, POLICY_ID);
            execute(connection, "INSERT IGNORE INTO document_copy "
                            + "(id, barcode, document_id, slot_id, status) VALUES "
                            + "(?, ?, ?, ?, 'AVAILABLE'), (?, ?, ?, ?, 'AVAILABLE')",
                    COPY_ONE, BARCODE_ONE, DOCUMENT_ID, SLOT_ID,
                    COPY_TWO, BARCODE_TWO, DOCUMENT_ID, SLOT_ID);
            insertReader(connection, READER_ONE, READER_USER_ONE, CARD_ONE, "IT Reader One");
            insertReader(connection, READER_TWO, READER_USER_TWO, CARD_TWO, "IT Reader Two");
            execute(connection, "INSERT IGNORE INTO person "
                            + "(id, person_type, `role`, username, password_hash, full_name) "
                            + "VALUES (?, 'LIBRARIAN', 'LIBRARIAN', ?, 'x', 'IT Librarian')",
                    LIBRARIAN, LIB_USER);
        }
        service = newService();
    }

    @AfterEach
    void cleanUp() throws Exception {
        clean();
    }

    @Test
    @DisplayName("hai thread cung muon mot ban sao: dung mot thang, mot bi tu choi")
    void concurrentCheckout_OneWinsAndOneIsRejected() throws Exception {
        insertToken(READER_ONE, COPY_ONE, TOKEN_ONE);
        insertToken(READER_TWO, COPY_ONE, TOKEN_TWO);
        CyclicBarrier barrier = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> first = pool.submit(() -> attempt(READER_ONE, COPY_ONE, TOKEN_ONE, barrier));
            Future<Boolean> second = pool.submit(() -> attempt(READER_TWO, COPY_ONE, TOKEN_TWO, barrier));

            assertThat(List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        } finally {
            pool.shutdownNow();
        }

        try (Connection connection = dataSource.getConnection()) {
            assertThat(copyStatus(connection, COPY_ONE)).isEqualTo("ON_LOAN");
            assertThat(loanCount(connection, COPY_ONE)).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("ma QR da dung khong muon duoc ban sao thu hai")
    void qrToken_CannotBeReused() throws Exception {
        insertToken(READER_ONE, COPY_ONE, TOKEN_ONE);
        service.checkout(READER_ONE, COPY_ONE, TOKEN_ONE, LIBRARIAN);

        assertThatThrownBy(() ->
                service.checkout(READER_ONE, COPY_TWO, TOKEN_ONE, LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("QR");

        try (Connection connection = dataSource.getConnection()) {
            assertThat(copyStatus(connection, COPY_TWO)).isEqualTo("AVAILABLE");
            assertThat(loanCount(connection, COPY_ONE)).isEqualTo(1);
            assertThat(tokenUsed(connection, TOKEN_ONE)).isTrue();
        }
    }

    @Test
    @DisplayName("tra tre 5 ngay sinh phieu phat dung so ngay va so tien theo clock")
    void lateReturn_CreatesOverdueFineFromClock() throws Exception {
        LocalDate dueDate = TODAY.minusDays(LATE_DAYS);
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "INSERT INTO loan "
                            + "(id, copy_id, reader_id, borrow_date, due_date, status) "
                            + "VALUES (?, ?, ?, ?, ?, 'BORROWED')",
                    SEED_LOAN, COPY_TWO, READER_ONE,
                    dueDate.minusDays(LOAN_DAYS), dueDate);
        }
        service.requestReturn(SEED_LOAN, READER_ONE);
        service.inspect(SEED_LOAN, false, LIBRARIAN);

        try (Connection connection = dataSource.getConnection()) {
            assertThat(loanStatus(connection, SEED_LOAN)).isEqualTo("RETURNED");
            assertThat(copyStatus(connection, COPY_TWO)).isEqualTo("AVAILABLE");
            assertThat(fineDaysLate(connection, SEED_LOAN)).isEqualTo(LATE_DAYS);
            assertThat(fineAmount(connection, SEED_LOAN)).isEqualByComparingTo(EXPECTED_FINE);
            assertThat(fineCount(connection, SEED_LOAN)).isEqualTo(1);
        }
    }

    private boolean attempt(String readerId, String copyId, String token, CyclicBarrier barrier)
            throws Exception {
        barrier.await(20, TimeUnit.SECONDS);
        try {
            service.checkout(readerId, copyId, token, LIBRARIAN);
            return true;
        } catch (LibraryException | DataAccessException rejected) {
            return false;
        }
    }

    private static LoanService newService() {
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
                        + "max_books_allowed) VALUES (?, ?, ?, ?, TRUE, ?)",
                id, card, READER_TYPE, TODAY.minusYears(1), QUOTA);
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
                            + "(SELECT id FROM loan WHERE copy_id IN (?, ?))",
                    COPY_ONE, COPY_TWO);
            execute(connection, "DELETE FROM notification_log WHERE target_person_id IN (?, ?)",
                    READER_ONE, READER_TWO);
            execute(connection, "DELETE FROM qr_token WHERE person_id IN (?, ?)",
                    READER_ONE, READER_TWO);
            execute(connection, "DELETE FROM loan WHERE copy_id IN (?, ?)", COPY_ONE, COPY_TWO);
            execute(connection, "DELETE FROM document_copy WHERE document_id = ?", DOCUMENT_ID);
            execute(connection, "DELETE FROM document_item WHERE id = ?", DOCUMENT_ID);
            execute(connection, "DELETE FROM person WHERE id IN (?, ?, ?)",
                    READER_ONE, READER_TWO, LIBRARIAN);
            execute(connection, "DELETE FROM slot WHERE id = ?", SLOT_ID);
            execute(connection, "DELETE FROM shelf WHERE id = ?", SHELF_ID);
            execute(connection, "DELETE FROM zone WHERE id = ?", ZONE_ID);
            execute(connection, "DELETE FROM loan_policy WHERE id = ?", POLICY_ID);
        }
    }

    private static String copyStatus(Connection connection, String copyId) throws SQLException {
        return singleString(connection, "SELECT status FROM document_copy WHERE id = ?", copyId);
    }

    private static int loanCount(Connection connection, String copyId) throws SQLException {
        return singleInt(connection, "SELECT COUNT(*) FROM loan WHERE copy_id = ?", copyId);
    }

    private static String loanStatus(Connection connection, String loanId) throws SQLException {
        return singleString(connection, "SELECT status FROM loan WHERE id = ?", loanId);
    }

    private static boolean tokenUsed(Connection connection, String rawToken) throws Exception {
        return singleInt(connection,
                "SELECT COUNT(*) FROM qr_token WHERE token_hash = ? AND used_at IS NOT NULL",
                sha256(rawToken)) == 1;
    }

    private static int fineCount(Connection connection, String loanId) throws SQLException {
        return singleInt(connection, "SELECT COUNT(*) FROM fine_record WHERE loan_id = ?", loanId);
    }

    private static int fineDaysLate(Connection connection, String loanId) throws SQLException {
        return singleInt(connection,
                "SELECT days_late FROM fine_record WHERE loan_id = ?", loanId);
    }

    private static BigDecimal fineAmount(Connection connection, String loanId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT amount FROM fine_record WHERE loan_id = ?")) {
            statement.setString(1, loanId);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                return resultSet.getBigDecimal(1);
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
