package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.DeskDao;
import quanlythuvien.dao.JdbcAuditDao;
import quanlythuvien.dao.JdbcDeskDao;
import quanlythuvien.dao.JdbcFineDao;
import quanlythuvien.dao.JdbcPersonDao;
import quanlythuvien.dao.JdbcReaderCodeDao;
import quanlythuvien.dao.JdbcReaderDao;
import quanlythuvien.dao.JdbcReservationDao;
import quanlythuvien.model.DamageLevel;
import quanlythuvien.service.fine.PerDayFineStrategy;
import quanlythuvien.model.DeskView;
import quanlythuvien.model.FineSummary;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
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
 * Desk workflow against the real MariaDB schema: persistent reader code and
 * its daily change, lookup of pending reservations, atomic handover and
 * return with condition assessment.
 */
@Tag("integration")
@DisplayName("DeskServiceIT - ma doc gia va quay giao nhan tren DB that")
class DeskServiceIT {

    private static final String POLICY_ID = "ITDPOL1";
    private static final String ZONE_ID = "ITDZ1";
    private static final String SHELF_ID = "ITDSH1";
    private static final String SLOT_ID = "ITDSL1";
    private static final String BOOK_ONE = "ITDDO1";
    private static final String BOOK_TWO = "ITDDO2";
    private static final String COPY_ONE = "ITDCP1";
    private static final String COPY_TWO = "ITDCP2";
    private static final String READER_ONE = "ITDP1";
    private static final String READER_TWO = "ITDP2";
    private static final String READER_THREE = "ITDP3";
    private static final String LIBRARIAN = "ITDLIB1";
    private static final String USER_ONE = "itdreader1";
    private static final String USER_TWO = "itdreader2";
    private static final String USER_THREE = "itdreader3";
    private static final String LIB_USER = "itdlibrarian";
    private static final String CARD_ONE = "ITDCARD1";
    private static final String CARD_TWO = "ITDCARD2";
    private static final String CARD_THREE = "ITDCARD3";
    private static final String BARCODE_ONE = "ITD-BC-1";
    private static final String BARCODE_TWO = "ITD-BC-2";
    private static final String RES_ONE = "ITDRES1";
    private static final String RES_TWO = "ITDRES2";
    private static final int LOAN_DAYS = 14;
    private static final int QUOTA = 3;
    private static final BigDecimal PRICE_ONE = new BigDecimal("100000.00");
    private static final BigDecimal PRICE_TWO = new BigDecimal("120000.00");
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 12);
    private static final Clock FIXED_CLOCK =
            Clock.fixed(TODAY.atTime(9, 0).atZone(ZONE).toInstant(), ZONE);

    private static HikariDataSource dataSource;
    private DeskService desk;
    private ReaderCodeService codes;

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
                            + "VALUES (?, 'IT desk 14', ?, 1)",
                    POLICY_ID, LOAN_DAYS);
            execute(connection, "INSERT IGNORE INTO zone (id, name, loan_policy_id, is_hold_area) "
                            + "VALUES (?, 'IT desk zone', ?, FALSE)",
                    ZONE_ID, POLICY_ID);
            execute(connection, "INSERT IGNORE INTO shelf (id, zone_id, code, name) "
                            + "VALUES (?, ?, 'ITK', 'IT desk shelf')",
                    SHELF_ID, ZONE_ID);
            execute(connection, "INSERT IGNORE INTO slot (id, shelf_id, row_code, code, capacity) "
                            + "VALUES (?, ?, 'ITD', 'ITO', 5)",
                    SLOT_ID, SHELF_ID);
            execute(connection, "INSERT IGNORE INTO document_item "
                            + "(id, doc_type, title, price, loan_policy_id) VALUES "
                            + "(?, 'BOOK', 'IT desk book one', ?, ?), "
                            + "(?, 'BOOK', 'IT desk book two', ?, ?)",
                    BOOK_ONE, PRICE_ONE, POLICY_ID, BOOK_TWO, PRICE_TWO, POLICY_ID);
            execute(connection, "INSERT IGNORE INTO document_copy "
                            + "(id, barcode, document_id, slot_id, status) VALUES "
                            + "(?, ?, ?, ?, 'AVAILABLE'), (?, ?, ?, ?, 'AVAILABLE')",
                    COPY_ONE, BARCODE_ONE, BOOK_ONE, SLOT_ID,
                    COPY_TWO, BARCODE_TWO, BOOK_TWO, SLOT_ID);
            insertReader(connection, READER_ONE, USER_ONE, CARD_ONE, "IT Desk One");
            insertReader(connection, READER_TWO, USER_TWO, CARD_TWO, "IT Desk Two");
            insertReader(connection, READER_THREE, USER_THREE, CARD_THREE, "IT Desk Three");
            execute(connection, "INSERT IGNORE INTO person "
                            + "(id, person_type, `role`, username, password_hash, full_name) "
                            + "VALUES (?, 'LIBRARIAN', 'LIBRARIAN', ?, 'x', 'IT Desk Librarian')",
                    LIBRARIAN, LIB_USER);
            execute(connection, "INSERT INTO reservation "
                            + "(id, reader_id, document_id, reservation_date, hold_expires_at, status) "
                            + "VALUES (?, ?, ?, ?, NULL, 'PENDING')",
                    RES_ONE, READER_ONE, BOOK_ONE,
                    LocalDateTime.of(2026, 12, 11, 9, 0));
            execute(connection, "INSERT INTO reservation "
                            + "(id, reader_id, document_id, reservation_date, hold_expires_at, status) "
                            + "VALUES (?, ?, ?, ?, NULL, 'PENDING')",
                    RES_TWO, READER_TWO, BOOK_TWO,
                    LocalDateTime.of(2026, 12, 11, 10, 0));
        }
        codes = new ReaderCodeService(new JdbcReaderCodeDao(dataSource::getConnection),
                ClockProvider.of(FIXED_CLOCK));
        desk = newDesk();
    }

    @AfterEach
    void cleanUp() throws Exception {
        clean();
    }

    @Test
    @DisplayName("ma doc gia tao mot lan, doi toi da mot lan/ngay, ma cu mat hieu luc ngay")
    void readerCode_CreatedPersistedAndChangedOncePerDay() throws Exception {
        String first = codes.getOrCreate(READER_ONE);
        assertThat(first).hasSize(8);
        assertThat(codes.resolve(first)).contains(READER_ONE);
        assertThat(codes.getOrCreate(READER_ONE)).isEqualTo(first);

        String changed = codes.change(READER_ONE);

        assertThat(changed).hasSize(8).isNotEqualTo(first);
        assertThat(codes.resolve(first)).isEmpty();
        assertThat(codes.resolve(changed)).contains(READER_ONE);
        assertThatThrownBy(() -> codes.change(READER_ONE))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("Hôm nay");
        try (Connection connection = dataSource.getConnection()) {
            assertThat(changedOn(connection, READER_ONE)).isEqualTo(TODAY);
            assertThat(codeCount(connection)).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("tra cuu ma hien tai khoan, dat truoc san sang giao va phieu dang muon")
    void deskLookup_ShowsReservationReady() throws Exception {
        String code = codes.getOrCreate(READER_ONE);

        DeskView view = desk.deskLookup(code.toLowerCase());

        assertThat(view.getProfile().getFullName()).isEqualTo("IT Desk One");
        assertThat(view.getReservations()).singleElement().satisfies(reservation -> {
            assertThat(reservation.getReservationId()).isEqualTo(RES_ONE);
            assertThat(reservation.isReady()).isTrue();
            assertThat(reservation.getStateLabel()).isEqualTo("Sẵn sàng giao");
        });
        assertThat(view.getBlockReason()).isNull();
        assertThat(view.getRemainingQuota()).isEqualTo(QUOTA);
    }

    @Test
    @DisplayName("giao sach dat truoc tao phieu muon, dong dat truoc va chuyen ban sao ON_LOAN")
    void handoverReserved_CreatesLoanAndFulfilsReservation() throws Exception {
        String code = codes.getOrCreate(READER_ONE);

        List<String> loans = desk.handoverReserved(code, List.of(RES_ONE), LIBRARIAN);

        assertThat(loans).hasSize(1);
        try (Connection connection = dataSource.getConnection()) {
            String loanId = loans.get(0);
            assertThat(loanStatus(connection, loanId)).isEqualTo("BORROWED");
            assertThat(dueDate(connection, loanId)).isEqualTo(TODAY.plusDays(LOAN_DAYS));
            assertThat(copyStatus(connection, COPY_ONE)).isEqualTo("ON_LOAN");
            assertThat(reservationStatus(connection, RES_ONE)).isEqualTo("FULFILLED");
            assertThat(reservationStatus(connection, RES_TWO)).isEqualTo("PENDING");
            assertThat(copyStatus(connection, COPY_TWO)).isEqualTo("AVAILABLE");
        }
        DeskView after = desk.deskLookup(code);
        assertThat(after.getReservations()).isEmpty();
        assertThat(after.getActiveLoans()).singleElement()
                .satisfies(loan -> assertThat(loan.loanId()).isEqualTo(loans.get(0)));
    }

    @Test
    @DisplayName("mot dong dat truoc sai se rollback toan bo giao dich, khong tao phieu nao")
    void handoverReserved_SecondLineRejected_RollsBackAll() throws Exception {
        String code = codes.getOrCreate(READER_ONE);

        assertThatThrownBy(() -> desk.handoverReserved(code, List.of(RES_ONE, RES_TWO), LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Đặt trước không thuộc độc giả này");

        try (Connection connection = dataSource.getConnection()) {
            assertThat(loanCount(connection)).isZero();
            assertThat(copyStatus(connection, COPY_ONE)).isEqualTo("AVAILABLE");
            assertThat(reservationStatus(connection, RES_ONE)).isEqualTo("PENDING");
            assertThat(reservationStatus(connection, RES_TWO)).isEqualTo("PENDING");
        }
    }

    @Test
    @DisplayName("nhan tra ban sao nguyen ven dong phieu, ban sao AVAILABLE, khong phat")
    void returnAtDesk_IntactCopy_ClosesLoanWithoutFine() throws Exception {
        String code = codes.getOrCreate(READER_ONE);
        String loanId = desk.handoverReserved(code, List.of(RES_ONE), LIBRARIAN).get(0);

        List<FineSummary> fines = desk.returnAtDesk(code, loanId, null, LIBRARIAN);

        assertThat(fines).isEmpty();
        try (Connection connection = dataSource.getConnection()) {
            assertThat(loanStatus(connection, loanId)).isEqualTo("RETURNED");
            assertThat(copyStatus(connection, COPY_ONE)).isEqualTo("AVAILABLE");
            assertThat(fineCount(connection, loanId)).isZero();
        }
    }

    @Test
    @DisplayName("nhan tra ban sao hong nang ghi DAMAGED va tao phat hong 50%")
    void returnAtDesk_HeavilyDamaged_RecordsDamageFine() throws Exception {
        String code = codes.getOrCreate(READER_ONE);
        String loanId = desk.handoverReserved(code, List.of(RES_ONE), LIBRARIAN).get(0);

        List<FineSummary> fines = desk.returnAtDesk(code, loanId, DamageLevel.HEAVY, LIBRARIAN);

        assertThat(fines).singleElement().satisfies(fine -> {
            assertThat(fine.getFineType().name()).isEqualTo("DAMAGE");
            assertThat(fine.getDamageLevel()).isEqualTo(DamageLevel.HEAVY);
            assertThat(fine.getAmount()).isEqualByComparingTo(new BigDecimal("50000.00"));
        });
        try (Connection connection = dataSource.getConnection()) {
            assertThat(loanStatus(connection, loanId)).isEqualTo("RETURNED");
            assertThat(copyStatus(connection, COPY_ONE)).isEqualTo("DAMAGED");
            assertThat(fineCount(connection, loanId)).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("nhan tra tre han tao phat tre theo so ngay tre")
    void returnAtDesk_LateReturn_CreatesOverdueFine() throws Exception {
        String code = codes.getOrCreate(READER_ONE);
        String loanId = desk.handoverReserved(code, List.of(RES_ONE), LIBRARIAN).get(0);
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "UPDATE loan SET borrow_date = ?, due_date = ? WHERE id = ?",
                    TODAY.minusDays(20), TODAY.minusDays(6), loanId);
        }

        List<FineSummary> fines = desk.returnAtDesk(code, loanId, null, LIBRARIAN);

        assertThat(fines).singleElement().satisfies(fine -> {
            assertThat(fine.getFineType().name()).isEqualTo("OVERDUE");
            assertThat(fine.getDaysLate()).isEqualTo(6);
            assertThat(fine.getAmount()).isEqualByComparingTo(new BigDecimal("3000.00"));
        });
    }

    @Test
    @DisplayName("muon truc tiep ban sao AVAILABLE tai quay tao phieu va chuyen ban sao ON_LOAN")
    void borrowAtDesk_AvailableCopy_CreatesLoan() throws Exception {
        deleteReservation(RES_ONE);
        String code = codes.getOrCreate(READER_TWO);

        String loanId = desk.borrowAtDesk(code, COPY_ONE, LIBRARIAN);

        try (Connection connection = dataSource.getConnection()) {
            assertThat(loanStatus(connection, loanId)).isEqualTo("BORROWED");
            assertThat(dueDate(connection, loanId)).isEqualTo(TODAY.plusDays(LOAN_DAYS));
            assertThat(copyStatus(connection, COPY_ONE)).isEqualTo("ON_LOAN");
            assertThat(loanCount(connection)).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("muon truc tiep ban sao khong con AVAILABLE bi tu choi, khong tao phieu")
    void borrowAtDesk_UnavailableCopy_IsRejected() throws Exception {
        deleteReservation(RES_ONE);
        String code = codes.getOrCreate(READER_TWO);
        desk.borrowAtDesk(code, COPY_ONE, LIBRARIAN);

        assertThatThrownBy(() -> desk.borrowAtDesk(code, COPY_ONE, LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Bản sao không sẵn sàng để mượn");

        try (Connection connection = dataSource.getConnection()) {
            assertThat(loanCount(connection)).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("muon chen hang bi tu choi khi ban AVAILABLE dang can cho dat truoc PENDING")
    void borrowAtDesk_PendingReservationWithoutReservedCopy_IsRejected() throws Exception {
        String code = codes.getOrCreate(READER_TWO);

        assertThatThrownBy(() -> desk.borrowAtDesk(code, COPY_ONE, LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Bản sao đang được giữ cho đặt trước");

        try (Connection connection = dataSource.getConnection()) {
            assertThat(copyStatus(connection, COPY_ONE)).isEqualTo("AVAILABLE");
            assertThat(loanCount(connection)).isZero();
            assertThat(reservationStatus(connection, RES_ONE)).isEqualTo("PENDING");
        }
    }

    @Test
    @DisplayName("hai thread cung muon mot ban sao: dung mot thang, mot bi tu choi")
    void borrowAtDesk_Concurrent_OneWinsAndOneIsRejected() throws Exception {
        deleteReservation(RES_ONE);
        String codeOne = codes.getOrCreate(READER_ONE);
        String codeTwo = codes.getOrCreate(READER_TWO);
        CyclicBarrier barrier = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> first = pool.submit(() -> attemptBorrow(codeOne, COPY_ONE, barrier));
            Future<Boolean> second = pool.submit(() -> attemptBorrow(codeTwo, COPY_ONE, barrier));

            assertThat(List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        } finally {
            pool.shutdownNow();
        }

        try (Connection connection = dataSource.getConnection()) {
            assertThat(copyStatus(connection, COPY_ONE)).isEqualTo("ON_LOAN");
            assertThat(loanCount(connection)).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("mot nguoi cho, hai thu thu tra hai ban song song: dung mot ban RESERVED")
    void returnAtDesk_ConcurrentTwoCopiesOnePending_KeepsOneReserved() throws Exception {
        String codeOne = codes.getOrCreate(READER_ONE);
        String codeTwo = codes.getOrCreate(READER_TWO);
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "UPDATE document_copy SET document_id = ? WHERE id = ?",
                    BOOK_ONE, COPY_TWO);
            execute(connection, "DELETE FROM reservation WHERE id = ?", RES_ONE);
        }
        for (int round = 0; round < 5; round++) {
            String firstLoan = desk.borrowAtDesk(codeOne, COPY_ONE, LIBRARIAN);
            String secondLoan = desk.borrowAtDesk(codeTwo, COPY_TWO, LIBRARIAN);
            try (Connection connection = dataSource.getConnection()) {
                execute(connection, "INSERT INTO reservation "
                                + "(id, reader_id, document_id, reservation_date, hold_expires_at, "
                                + "status) VALUES (?, ?, ?, ?, NULL, 'PENDING')",
                        RES_ONE, READER_THREE, BOOK_ONE, LocalDateTime.of(2026, 12, 12, 9, 0));
            }
            CyclicBarrier barrier = new CyclicBarrier(2);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                Future<Boolean> first =
                        pool.submit(() -> attemptReturn(codeOne, firstLoan, barrier));
                Future<Boolean> second =
                        pool.submit(() -> attemptReturn(codeTwo, secondLoan, barrier));
                assertThat(List.of(first.get(30, TimeUnit.SECONDS),
                        second.get(30, TimeUnit.SECONDS))).containsOnly(true);
            } finally {
                pool.shutdownNow();
            }
            try (Connection connection = dataSource.getConnection()) {
                assertThat(List.of(copyStatus(connection, COPY_ONE),
                        copyStatus(connection, COPY_TWO)))
                        .containsExactlyInAnyOrder("RESERVED", "AVAILABLE");
                assertThat(reservationStatus(connection, RES_ONE)).isEqualTo("PENDING");
            }
            resetRound();
        }
    }

    @Test
    @DisplayName("giao sach, huy va tra cung luc voi quet het han: khong deadlock, bat bien duoc giu")
    void handoverCancelReturnSweep_ConcurrentOnOneDocument_StayConsistent() throws Exception {
        String codeOne = codes.getOrCreate(READER_ONE);
        String codeTwo = codes.getOrCreate(READER_TWO);
        String codeThree = codes.getOrCreate(READER_THREE);
        ReservationService reservations = new ReservationService(
                new JdbcReservationDao(dataSource::getConnection), ClockProvider.of(FIXED_CLOCK));
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "UPDATE document_copy SET document_id = ? WHERE id = ?",
                    BOOK_ONE, COPY_TWO);
        }
        LocalDateTime holdUntil = TODAY.plusDays(1).atTime(10, 0);
        for (int round = 0; round < 25; round++) {
            resetConcurrentRound();
            try (Connection connection = dataSource.getConnection()) {
                execute(connection, "INSERT INTO reservation "
                                + "(id, reader_id, document_id, reservation_date, "
                                + "hold_expires_at, status) VALUES (?, ?, ?, ?, ?, 'PENDING')",
                        RES_ONE, READER_ONE, BOOK_ONE,
                        LocalDateTime.of(2026, 12, 11, 9, 0), holdUntil);
                execute(connection, "UPDATE document_copy SET status = 'RESERVED' WHERE id = ?",
                        COPY_TWO);
            }
            String loanId = desk.borrowAtDesk(codeThree, COPY_ONE, LIBRARIAN);
            try (Connection connection = dataSource.getConnection()) {
                execute(connection, "INSERT INTO reservation "
                                + "(id, reader_id, document_id, reservation_date, "
                                + "hold_expires_at, status) VALUES (?, ?, ?, ?, NULL, 'PENDING')",
                        RES_TWO, READER_TWO, BOOK_ONE, LocalDateTime.of(2026, 12, 11, 10, 0));
            }
            CyclicBarrier barrier = new CyclicBarrier(4);
            ExecutorService pool = Executors.newFixedThreadPool(4);
            try {
                Future<Boolean> handover = pool.submit(() -> {
                    barrier.await(20, TimeUnit.SECONDS);
                    desk.handoverReserved(codeOne, List.of(RES_ONE), LIBRARIAN);
                    return true;
                });
                Future<Boolean> cancel = pool.submit(() -> {
                    barrier.await(20, TimeUnit.SECONDS);
                    reservations.cancel(RES_TWO, READER_TWO);
                    return true;
                });
                Future<Boolean> returned = pool.submit(() -> {
                    barrier.await(20, TimeUnit.SECONDS);
                    desk.returnAtDesk(codeThree, loanId, null, LIBRARIAN);
                    return true;
                });
                Future<Integer> sweep = pool.submit(() -> {
                    barrier.await(20, TimeUnit.SECONDS);
                    return reservations.expireHolds();
                });
                assertThat(List.of(handover.get(30, TimeUnit.SECONDS),
                        cancel.get(30, TimeUnit.SECONDS),
                        returned.get(30, TimeUnit.SECONDS))).containsOnly(true);
                assertThat(sweep.get(30, TimeUnit.SECONDS)).isNotNull();
            } finally {
                pool.shutdownNow();
            }
            try (Connection connection = dataSource.getConnection()) {
                assertThat(reservationStatus(connection, RES_ONE)).isEqualTo("FULFILLED");
                assertThat(reservationStatus(connection, RES_TWO)).isEqualTo("CANCELLED");
                assertThat(loanStatus(connection, loanId)).isEqualTo("RETURNED");
                assertThat(List.of(copyStatus(connection, COPY_ONE),
                        copyStatus(connection, COPY_TWO)))
                        .containsExactlyInAnyOrder("ON_LOAN", "AVAILABLE");
                assertThat(count(connection, "SELECT COUNT(*) FROM reservation "
                        + "WHERE document_id = ? AND status = 'PENDING'", BOOK_ONE)).isZero();
                assertThat(count(connection, "SELECT COUNT(*) FROM document_copy "
                        + "WHERE document_id = ? AND status = 'RESERVED'", BOOK_ONE)).isZero();
            }
        }
    }

    private void resetConcurrentRound() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "DELETE FROM fine_record WHERE loan_id IN "
                    + "(SELECT id FROM loan WHERE copy_id IN (?, ?))", COPY_ONE, COPY_TWO);
            execute(connection, "DELETE FROM loan WHERE copy_id IN (?, ?)", COPY_ONE, COPY_TWO);
            execute(connection, "DELETE FROM reservation WHERE id IN (?, ?)", RES_ONE, RES_TWO);
            execute(connection, "SET @skip_loan_triggers = 1");
            execute(connection, "UPDATE document_copy SET status = 'AVAILABLE' "
                    + "WHERE id IN (?, ?)", COPY_ONE, COPY_TWO);
            execute(connection, "SET @skip_loan_triggers = 0");
        }
    }

    private boolean attemptReturn(String code, String loanId, CyclicBarrier barrier)
            throws Exception {
        barrier.await(20, TimeUnit.SECONDS);
        try {
            desk.returnAtDesk(code, loanId, null, LIBRARIAN);
            return true;
        } catch (LibraryException | DataAccessException rejected) {
            return false;
        }
    }

    private void resetRound() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "DELETE FROM fine_record WHERE loan_id IN "
                    + "(SELECT id FROM loan WHERE copy_id IN (?, ?))", COPY_ONE, COPY_TWO);
            execute(connection, "DELETE FROM loan WHERE copy_id IN (?, ?)", COPY_ONE, COPY_TWO);
            execute(connection, "UPDATE document_copy SET status = 'AVAILABLE' "
                    + "WHERE id IN (?, ?)", COPY_ONE, COPY_TWO);
            execute(connection, "DELETE FROM reservation WHERE id IN (?, ?)", RES_ONE, RES_TWO);
        }
    }

    private void deleteReservation(String reservationId) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "DELETE FROM reservation WHERE id = ?", reservationId);
        }
    }

    private boolean attemptBorrow(String code, String copyId, CyclicBarrier barrier)
            throws Exception {
        barrier.await(20, TimeUnit.SECONDS);
        try {
            desk.borrowAtDesk(code, copyId, LIBRARIAN);
            return true;
        } catch (LibraryException | DataAccessException rejected) {
            return false;
        }
    }

    private static DeskService newDesk() {
        ConnectionProvider provider = dataSource::getConnection;
        ClockProvider clock = ClockProvider.of(FIXED_CLOCK);
        ReaderService readers = new ReaderService(new JdbcPersonDao(provider),
                new JdbcReaderDao(provider), clock);
        DeskDao loanDao = new JdbcDeskDao(provider, new JdbcReservationDao(provider));
        FineService fines = new FineService(new JdbcFineDao(provider),
                new PerDayFineStrategy(), clock, new AuditService(new JdbcAuditDao()));
        return new DeskService(new ReaderCodeService(new JdbcReaderCodeDao(provider), clock),
                readers, loanDao, clock, fines, NotificationCenter.create());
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

    private static void clean() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "DELETE FROM fine_record WHERE loan_id IN "
                            + "(SELECT id FROM loan WHERE copy_id IN (?, ?))",
                    COPY_ONE, COPY_TWO);
            execute(connection, "DELETE FROM notification_log WHERE target_person_id IN (?, ?, ?)",
                    READER_ONE, READER_TWO, READER_THREE);
            execute(connection, "DELETE FROM loan WHERE copy_id IN (?, ?)", COPY_ONE, COPY_TWO);
            execute(connection, "DELETE FROM reservation WHERE id IN (?, ?)", RES_ONE, RES_TWO);
            execute(connection, "DELETE FROM document_copy WHERE document_id IN (?, ?)",
                    BOOK_ONE, BOOK_TWO);
            execute(connection, "DELETE FROM document_item WHERE id IN (?, ?)",
                    BOOK_ONE, BOOK_TWO);
            execute(connection, "DELETE FROM person WHERE id IN (?, ?, ?, ?)",
                    READER_ONE, READER_TWO, READER_THREE, LIBRARIAN);
            execute(connection, "DELETE FROM slot WHERE id = ?", SLOT_ID);
            execute(connection, "DELETE FROM shelf WHERE id = ?", SHELF_ID);
            execute(connection, "DELETE FROM zone WHERE id = ?", ZONE_ID);
            execute(connection, "DELETE FROM loan_policy WHERE id = ?", POLICY_ID);
        }
    }

    private static LocalDate changedOn(Connection connection, String readerId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT changed_on FROM reader_code WHERE person_id = ?")) {
            statement.setString(1, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                return resultSet.getObject("changed_on", LocalDate.class);
            }
        }
    }

    private static int codeCount(Connection connection) throws SQLException {
        return count(connection, "SELECT COUNT(*) FROM reader_code WHERE person_id IN (?, ?)",
                READER_ONE, READER_TWO);
    }

    private static int loanCount(Connection connection) throws SQLException {
        return count(connection, "SELECT COUNT(*) FROM loan WHERE copy_id IN (?, ?)",
                COPY_ONE, COPY_TWO);
    }

    private static int fineCount(Connection connection, String loanId) throws SQLException {
        return count(connection, "SELECT COUNT(*) FROM fine_record WHERE loan_id = ?", loanId);
    }

    private static String loanStatus(Connection connection, String loanId) throws SQLException {
        return singleString(connection, "SELECT status FROM loan WHERE id = ?", loanId);
    }

    private static LocalDate dueDate(Connection connection, String loanId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT due_date FROM loan WHERE id = ?")) {
            statement.setString(1, loanId);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                return resultSet.getObject("due_date", LocalDate.class);
            }
        }
    }

    private static String copyStatus(Connection connection, String copyId) throws SQLException {
        return singleString(connection, "SELECT status FROM document_copy WHERE id = ?", copyId);
    }

    private static String reservationStatus(Connection connection, String reservationId)
            throws SQLException {
        return singleString(connection, "SELECT status FROM reservation WHERE id = ?",
                reservationId);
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

    private static int count(Connection connection, String sql, String... values)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < values.length; index++) {
                statement.setString(index + 1, values[index]);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                return resultSet.getInt(1);
            }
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
