package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.PersonDao;
import quanlythuvien.dao.ReaderDao;
import quanlythuvien.model.LoanHistory;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.Page;
import quanlythuvien.model.ReaderForm;
import quanlythuvien.model.ReaderProfile;
import quanlythuvien.model.ReaderType;
import quanlythuvien.service.policy.BorrowPolicies;

import java.sql.Connection;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Reader quota, lock and validation rules. DAOs are faked so the tests describe
 * the service contract without a database.
 */
@DisplayName("ReaderService - quota, lock and reader forms")
class ReaderServiceTest {

    private static final String READER_ID = "P-READER";
    private static final String ACTOR = "P-LIBRARIAN";
    private static final String CARD_NUMBER = "CARD-001";
    private static final LocalDate MEMBERSHIP = LocalDate.of(2024, 9, 1);
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Instant NOW = Instant.parse("2026-12-06T03:00:00Z");

    private FakePersonDao personDao;
    private FakeReaderDao readerDao;
    private ReaderService service;

    @BeforeEach
    void setUp() {
        personDao = new FakePersonDao();
        readerDao = new FakeReaderDao();
        Clock clock = Clock.fixed(NOW, ZONE);
        service = new ReaderService(personDao, readerDao, ClockProvider.of(clock));
    }

    @Test
    @DisplayName("student with 3 active loans has no remaining quota and cannot borrow")
    void studentWithThreeActiveLoans_CannotBorrow() {
        personDao.put(profile(ReaderType.STUDENT, true));
        readerDao.activeLoans = 3;

        assertThat(service.currentLoans(READER_ID)).isEqualTo(3);
        assertThat(service.remainingQuota(READER_ID)).isZero();
        assertThat(service.canBorrow(READER_ID)).isFalse();
    }

    @Test
    @DisplayName("locked card blocks borrowing even with full quota")
    void lockedCard_CannotBorrowEvenWithQuota() {
        personDao.put(profile(ReaderType.STUDENT, false));

        assertThat(service.remainingQuota(READER_ID)).isEqualTo(3);
        assertThat(service.canBorrow(READER_ID)).isFalse();
    }

    @Test
    @DisplayName("lecturer quota is 10 books")
    void lecturer_GetsTenBooks() {
        personDao.put(profile(ReaderType.LECTURER, true));

        assertThat(service.remainingQuota(READER_ID)).isEqualTo(10);
        assertThat(service.canBorrow(READER_ID)).isTrue();
    }

    @Test
    @DisplayName("unpaid fine blocks borrowing with its own reason")
    void unpaidFine_CannotBorrow() {
        personDao.put(profile(ReaderType.STUDENT, true));
        readerDao.unpaidFines = 1L;

        assertThat(service.canBorrow(READER_ID)).isFalse();
        assertThat(service.borrowBlockReason(profile(ReaderType.STUDENT, true)))
                .contains("Độc giả còn phạt chưa thanh toán");
    }

    @Test
    @DisplayName("remaining quota never drops below zero")
    void remainingQuota_IsFlooredAtZero() {
        personDao.put(profile(ReaderType.STUDENT, true));
        readerDao.activeLoans = 5;

        assertThat(service.remainingQuota(READER_ID)).isZero();
    }

    @Test
    @DisplayName("lock(true) deactivates the card and lock(false) reactivates it")
    void lock_TogglesCardActiveFlag() {
        personDao.put(profile(ReaderType.STUDENT, true));

        service.lock(READER_ID, true, ACTOR);
        assertThat(readerDao.active).isFalse();

        service.lock(READER_ID, false, ACTOR);
        assertThat(readerDao.active).isTrue();
    }

    @Test
    @DisplayName("create rejects a blank full name before touching the DAO")
    void create_WithBlankFullName_ThrowsLibraryException() {
        ReaderForm form = validForm();
        form.setFullName("   ");

        assertThatThrownBy(() -> service.create(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Họ tên không được để trống");
        assertThat(readerDao.created).isFalse();
    }

    @Test
    @DisplayName("create rejects a missing password")
    void create_WithBlankPassword_ThrowsLibraryException() {
        ReaderForm form = validForm();
        form.setPassword("   ");

        assertThatThrownBy(() -> service.create(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Mật khẩu không được để trống");
        assertThat(readerDao.created).isFalse();
    }

    @Test
    @DisplayName("create rejects a password shorter than 8 characters")
    void create_WithShortPassword_ThrowsLibraryException() {
        ReaderForm form = validForm();
        form.setPassword("ngắn7");

        assertThatThrownBy(() -> service.create(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Mật khẩu phải có ít nhất 8 ký tự");
        assertThat(readerDao.created).isFalse();
    }

    @Test
    @DisplayName("create stores a hash that verifies against the raw password")
    void create_WithPassword_StoresVerifiableHash() {
        ReaderForm form = validForm();
        form.setPassword("matkhau123");

        service.create(form);

        assertThat(form.getPasswordHash()).isNotBlank();
        assertThat(PasswordHasher.verify(form.getPasswordHash(), "matkhau123"))
                .isTrue();
        assertThat(readerDao.created).isTrue();
    }

    @Test
    @DisplayName("update with a blank password keeps the stored hash")
    void update_WithBlankPassword_KeepsStoredHash() {
        ReaderForm form = validForm();
        form.setPassword("");

        service.update(READER_ID, form, ACTOR);

        assertThat(readerDao.lastForm).isSameAs(form);
        assertThat(form.getPasswordHash()).isNull();
    }

    @Test
    @DisplayName("update with a new password replaces the hash")
    void update_WithPassword_ReplacesHash() {
        ReaderForm form = validForm();
        form.setPassword("moikhoa123");

        service.update(READER_ID, form, ACTOR);

        assertThat(PasswordHasher.verify(form.getPasswordHash(), "moikhoa123"))
                .isTrue();
    }

    @Test
    @DisplayName("lock on an unknown reader throws LibraryException")
    void lock_WithUnknownReader_ThrowsLibraryException() {
        assertThatThrownBy(() -> service.lock("PSNKHONGTONTAI", true, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Không tìm thấy độc giả");
        assertThat(readerDao.lockCalls).isZero();
    }

    @Test
    @DisplayName("page clamps an absurd page number to the catalog upper bound")
    void page_WithHugePage_ClampsToMaxPage() {
        personDao.put(profile(ReaderType.STUDENT, true));

        Page<ReaderProfile> page = service.page(null, Integer.MAX_VALUE, 20);

        assertThat(page.page()).isEqualTo(CatalogService.MAX_PAGE);
        assertThat(personDao.lastPage).isEqualTo(CatalogService.MAX_PAGE);
    }

    @Test
    @DisplayName("create rejects a malformed email")
    void create_WithBadEmail_ThrowsLibraryException() {
        ReaderForm form = validForm();
        form.setEmail("khong-hop-le");

        assertThatThrownBy(() -> service.create(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Email không hợp lệ");
    }

    @Test
    @DisplayName("create rejects a membership date in the future")
    void create_WithFutureMembershipDate_ThrowsLibraryException() {
        ReaderForm form = validForm();
        form.setMembershipDate("2030-01-01");

        assertThatThrownBy(() -> service.create(form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Ngày cấp thẻ không được ở tương lai");
    }

    @Test
    @DisplayName("create stores the policy quota for the selected reader type")
    void create_UsesPolicyQuota() {
        service.create(validForm());

        assertThat(readerDao.lastMaxBooks).isEqualTo(10);
        assertThat(readerDao.created).isTrue();
    }

    @Test
    @DisplayName("create translates a duplicate-card integrity failure")
    void create_WithDuplicateCard_ThrowsTranslatedMessage() {
        readerDao.createFailure = new DataAccessException("insert",
                new SQLIntegrityConstraintViolationException(
                        "Duplicate entry 'CARD-001' for key 'reader_detail.uq_reader_card'"));

        assertThatThrownBy(() -> service.create(validForm()))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Mã thẻ đã tồn tại");
    }

    @Test
    @DisplayName("history returns a page with the total row count")
    void history_ReturnsPagedLoans() {
        readerDao.history.add(loan());

        Page<LoanHistory> page = service.history(READER_ID, 1, 10);

        assertThat(page.getItems()).hasSize(1);
        assertThat(page.getTotal()).isEqualTo(1);
        assertThat(page.getItems().get(0).getStatusLabel()).isEqualTo("Đang mượn");
    }

    private static ReaderForm validForm() {
        ReaderForm form = new ReaderForm();
        form.setUsername("gv01");
        form.setFullName("Nguyễn Văn A");
        form.setEmail("a@example.com");
        form.setPhone("0901234567");
        form.setAddress("Hà Nội");
        form.setCardNumber(CARD_NUMBER);
        form.setReaderType("LECTURER");
        form.setMembershipDate("2024-09-01");
        form.setActive(true);
        form.setActivePresent(true);
        form.setPassword("matkhau123");
        return form;
    }

    private static ReaderProfile profile(ReaderType type, boolean active) {
        return new ReaderProfile(READER_ID, "reader01", "Nguyễn Văn A", "a@example.com",
                "0901234567", "Hà Nội", CARD_NUMBER, type, MEMBERSHIP, active, null, BorrowPolicies.forType(type).maxBooks());
    }

    private static final class FakePersonDao implements PersonDao {

        private final Map<String, ReaderProfile> rows = new HashMap<>();
        private int lastPage;

        void put(ReaderProfile profile) {
            rows.put(profile.getPersonId(), profile);
        }

        @Override
        public Optional<ReaderProfile> find(String personId) {
            return Optional.ofNullable(rows.get(personId));
        }

        @Override
        public Optional<ReaderProfile> find(Connection connection, String personId) {
            return find(personId);
        }

        @Override
        public List<ReaderProfile> search(String keyword, int page, int size) {
            lastPage = page;
            return new ArrayList<>(rows.values());
        }

        @Override
        public long count(String keyword) {
            return rows.size();
        }
    }

    private static final class FakeReaderDao implements ReaderDao {

        private int activeLoans;
        private long unpaidFines;
        private boolean active = true;
        private boolean created;
        private int lastMaxBooks;
        private int lockCalls;
        private ReaderForm lastForm;
        private DataAccessException createFailure;
        private final List<LoanHistory> history = new ArrayList<>();

        @Override
        public int activeLoanCount(String readerId) {
            return activeLoans;
        }

        @Override
        public int activeLoanCount(Connection connection, String readerId) {
            return activeLoans;
        }

        @Override
        public long countUnpaidFines(String readerId) {
            return unpaidFines;
        }

        @Override
        public long countUnpaidFines(Connection connection, String readerId) {
            return unpaidFines;
        }

        @Override
        public List<LoanHistory> history(String readerId, int page, int size) {
            return history;
        }

        @Override
        public long countHistory(String readerId) {
            return history.size();
        }

        @Override
        public String create(ReaderForm form, int maxBooksAllowed) {
            if (createFailure != null) {
                throw createFailure;
            }
            created = true;
            lastForm = form;
            lastMaxBooks = maxBooksAllowed;
            return READER_ID;
        }

        @Override
        public void update(ReaderForm form, int maxBooksAllowed, String actorId) {
            lastForm = form;
            lastMaxBooks = maxBooksAllowed;
        }

        @Override
        public void setActive(String personId, boolean active, String actorId) {
            lockCalls++;
            this.active = active;
        }
    }

    private static LoanHistory loan() {
        return new LoanHistory("L-1", "Lập trình Java", LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 15), null, LoanStatus.BORROWED);
    }
}
