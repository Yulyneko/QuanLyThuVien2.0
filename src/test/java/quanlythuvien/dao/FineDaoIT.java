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
import quanlythuvien.service.fine.PerDayFineStrategy;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Real-database proof of fine idempotency, collection and waiver rules
 * (R34/R36/R37/R38).
 * <p>
 * Runs only when {@code DB_IT_URL} is set. All rows carry an {@code ITF}
 * identifier and are removed around each test, so demo data is untouched.
 * </p>
 */
@Tag("integration")
@DisplayName("FineDaoIT - tinh phat idempotent, thu va mien phat tren DB that")
class FineDaoIT {

    private static final String POLICY_ID = "ITFP14";
    private static final String ZONE_ID = "ITFZ1";
    private static final String SHELF_ID = "ITFS1";
    private static final String SLOT_ID = "ITFSL1";
    private static final String DOCUMENT_ID = "ITFDOC1";
    private static final String COPY_ID = "ITFCP1";
    private static final String READER_ID = "ITFR1";
    private static final String LIBRARIAN = "ITFLIB1";
    private static final String ADMIN = "ITFADM1";
    private static final String LOAN_ID = "ITFLOAN1";
    private static final String READER_USER = "itfreader";
    private static final String LIB_USER = "itflibrarian";
    private static final String ADMIN_USER = "itfadmin";
    private static final String CARD = "ITFCARD1";
    private static final String BARCODE = "ITF-BC-1";
    private static final String WAIVER_REASON = "Gia dinh kho khan";
    private static final int LOAN_DAYS = 14;
    private static final int QUOTA = 3;
    private static final int LATE_DAYS = 3;
    private static final BigDecimal PRICE = new BigDecimal("100000.00");
    private static final BigDecimal EXPECTED_FINE = new BigDecimal("1500.00");
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 12);
    private static final Clock FIXED_CLOCK =
            Clock.fixed(TODAY.atTime(9, 0).atZone(ZONE).toInstant(), ZONE);

    private static HikariDataSource dataSource;
    private FineService service;

    @BeforeAll
    static void openPool() {
        String url = System.getenv("DB_IT_URL");
        assumeTrue(url != null && !url.isBlank(),
                "DB_IT_URL is not set, skipping the real-database test");
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(System.getenv().getOrDefault("DB_IT_USER", "root"));
        config.setPassword(System.getenv().getOrDefault("DB_IT_PASSWORD", ""));
        config.setMaximumPoolSize(6);
        dataSource = new HikariDataSource(config);
    }

    @BeforeEach
    void seed() throws Exception {
        clean();
        LocalDate dueDate = TODAY.minusDays(LATE_DAYS);
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "INSERT IGNORE INTO loan_policy (id, name, loan_days, max_renewals) "
                            + "VALUES (?, 'IT fine policy', ?, 0)",
                    POLICY_ID, LOAN_DAYS);
            execute(connection, "INSERT IGNORE INTO zone (id, name, loan_policy_id, is_hold_area) "
                            + "VALUES (?, 'IT fine zone', ?, FALSE)",
                    ZONE_ID, POLICY_ID);
            execute(connection, "INSERT IGNORE INTO shelf (id, zone_id, code, name) "
                            + "VALUES (?, ?, 'ITK', 'IT fine shelf')",
                    SHELF_ID, ZONE_ID);
            execute(connection, "INSERT IGNORE INTO slot (id, shelf_id, row_code, code, capacity) "
                            + "VALUES (?, ?, 'ITD', 'ITO', 5)",
                    SLOT_ID, SHELF_ID);
            execute(connection, "INSERT IGNORE INTO document_item "
                            + "(id, doc_type, title, price, loan_policy_id) "
                            + "VALUES (?, 'BOOK', 'IT fine book', ?, ?)",
                    DOCUMENT_ID, PRICE, POLICY_ID);
            execute(connection, "INSERT IGNORE INTO document_copy "
                            + "(id, barcode, document_id, slot_id, status) "
                            + "VALUES (?, ?, ?, ?, 'AVAILABLE')",
                    COPY_ID, BARCODE, DOCUMENT_ID, SLOT_ID);
            execute(connection, "INSERT IGNORE INTO person "
                            + "(id, person_type, `role`, username, password_hash, full_name) VALUES "
                            + "(?, 'READER', 'READER', ?, 'x', 'IT Fine Reader'), "
                            + "(?, 'LIBRARIAN', 'LIBRARIAN', ?, 'x', 'IT Fine Librarian'), "
                            + "(?, 'ADMIN', 'ADMIN', ?, 'x', 'IT Fine Admin')",
                    READER_ID, READER_USER, LIBRARIAN, LIB_USER, ADMIN, ADMIN_USER);
            execute(connection, "INSERT IGNORE INTO reader_detail "
                            + "(person_id, card_number, reader_type, membership_date, active, "
                            + "max_books_allowed) VALUES (?, ?, 'STUDENT', ?, TRUE, ?)",
                    READER_ID, CARD, TODAY.minusYears(1), QUOTA);
            execute(connection, "INSERT INTO loan "
                            + "(id, copy_id, reader_id, borrow_date, due_date, status) "
                            + "VALUES (?, ?, ?, ?, ?, 'BORROWED')",
                    LOAN_ID, COPY_ID, READER_ID, dueDate.minusDays(LOAN_DAYS), dueDate);
        }
        service = new FineService(new JdbcFineDao(dataSource::getConnection),
                new PerDayFineStrategy(), ClockProvider.of(FIXED_CLOCK),
                new AuditService(new JdbcAuditDao()));
    }

    @AfterEach
    void cleanUp() throws Exception {
        clean();
    }

    @Test
    @DisplayName("assess hai lan chi sinh mot phieu phat voi cung so tien")
    void assess_Twice_IsIdempotent() throws Exception {
        service.assess(LOAN_ID, TODAY);
        service.assess(LOAN_ID, TODAY);

        try (Connection connection = dataSource.getConnection()) {
            assertThat(fineCount(connection)).isEqualTo(1);
            assertThat(fineDaysLate(connection)).isEqualTo(LATE_DAYS);
            assertThat(fineAmount(connection)).isEqualByComparingTo(EXPECTED_FINE);
        }
    }

    @Test
    @DisplayName("pay ghi paid, payment_date va collected_by, thu lai bi tu choi")
    void pay_SetsCollectionFieldsAndRejectsSecondPayment() throws Exception {
        service.assess(LOAN_ID, TODAY);
        String fineId = fineId();
        service.pay(fineId, LIBRARIAN);

        try (Connection connection = dataSource.getConnection()) {
            assertThat(paid(connection, fineId)).isTrue();
            assertThat(paymentDate(connection, fineId)).isEqualTo(TODAY);
            assertThat(collectedBy(connection, fineId)).isEqualTo(LIBRARIAN);
        }
        assertThatThrownBy(() -> service.pay(fineId, LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("đã được thu");
    }

    @Test
    @DisplayName("waive bat buoc ly do va chi ADMIN, ghi audit mot lan")
    void waive_RequiresAdminAndReason() throws Exception {
        service.assess(LOAN_ID, TODAY);
        String fineId = fineId();

        assertThatThrownBy(() -> service.waive(fineId, "   ", ADMIN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("Lý do");
        assertThatThrownBy(() -> service.waive(fineId, WAIVER_REASON, LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("quản trị viên");

        service.waive(fineId, WAIVER_REASON, ADMIN);

        try (Connection connection = dataSource.getConnection()) {
            assertThat(waivedBy(connection, fineId)).isEqualTo(ADMIN);
            assertThat(waivedReason(connection, fineId)).isEqualTo(WAIVER_REASON);
            assertThat(waiverAuditCount(connection, fineId)).isEqualTo(1);
            assertThat(legacyWaiverAuditCount(connection, fineId)).isZero();
        }
        assertThatThrownBy(() -> service.pay(fineId, LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("đã được miễn");
    }

    private static String fineId() throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id FROM fine_record WHERE loan_id = ? AND fine_type = 'OVERDUE'")) {
            statement.setString(1, LOAN_ID);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                return resultSet.getString(1);
            }
        }
    }

    private static int fineCount(Connection connection) throws SQLException {
        return singleInt(connection, "SELECT COUNT(*) FROM fine_record WHERE loan_id = ?");
    }

    private static int fineDaysLate(Connection connection) throws SQLException {
        return singleInt(connection, "SELECT days_late FROM fine_record WHERE loan_id = ?");
    }

    private static BigDecimal fineAmount(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT amount FROM fine_record WHERE loan_id = ?")) {
            statement.setString(1, LOAN_ID);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                return resultSet.getBigDecimal(1);
            }
        }
    }

    private static boolean paid(Connection connection, String fineId) throws SQLException {
        return singleInt(connection, "SELECT paid FROM fine_record WHERE id = ?", fineId) == 1;
    }

    private static LocalDate paymentDate(Connection connection, String fineId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT payment_date FROM fine_record WHERE id = ?")) {
            statement.setString(1, fineId);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                return resultSet.getObject(1, LocalDate.class);
            }
        }
    }

    private static String collectedBy(Connection connection, String fineId) throws SQLException {
        return singleString(connection, "SELECT collected_by FROM fine_record WHERE id = ?",
                fineId);
    }

    private static String waivedBy(Connection connection, String fineId) throws SQLException {
        return singleString(connection, "SELECT waived_by FROM fine_record WHERE id = ?", fineId);
    }

    private static String waivedReason(Connection connection, String fineId) throws SQLException {
        return singleString(connection, "SELECT waived_reason FROM fine_record WHERE id = ?",
                fineId);
    }

    private static int waiverAuditCount(Connection connection, String fineId) throws SQLException {
        return singleInt(connection,
                "SELECT COUNT(*) FROM audit_log WHERE action = 'FINE_WAIVED' AND entity_id = ?",
                fineId);
    }

    private static int legacyWaiverAuditCount(Connection connection, String fineId)
            throws SQLException {
        return singleInt(connection,
                "SELECT COUNT(*) FROM audit_log WHERE action = 'WAIVE_FINE' AND entity_id = ?",
                fineId);
    }

    private static int singleInt(Connection connection, String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, LOAN_ID);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                return resultSet.getInt(1);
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

    private static void clean() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "DELETE FROM fine_record WHERE loan_id = ?", LOAN_ID);
            execute(connection, "DELETE FROM audit_log WHERE actor_id IN (?, ?)", ADMIN, LIBRARIAN);
            execute(connection, "DELETE FROM notification_log WHERE target_person_id = ?", READER_ID);
            execute(connection, "DELETE FROM loan WHERE id = ?", LOAN_ID);
            execute(connection, "DELETE FROM document_copy WHERE id = ?", COPY_ID);
            execute(connection, "DELETE FROM document_item WHERE id = ?", DOCUMENT_ID);
            execute(connection, "DELETE FROM person WHERE id IN (?, ?, ?)",
                    READER_ID, LIBRARIAN, ADMIN);
            execute(connection, "DELETE FROM slot WHERE id = ?", SLOT_ID);
            execute(connection, "DELETE FROM shelf WHERE id = ?", SHELF_ID);
            execute(connection, "DELETE FROM zone WHERE id = ?", ZONE_ID);
            execute(connection, "DELETE FROM loan_policy WHERE id = ?", POLICY_ID);
        }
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
