package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.ReaderCodeDao;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ReaderCodeService - persistent code, daily change and lookup")
class ReaderCodeServiceTest {

    private static final String READER_ID = "P001";
    private static final Instant MORNING = Instant.parse("2026-12-17T02:00:00Z");
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Test
    @DisplayName("getOrCreate generates an 8-character code without ambiguous characters")
    void getOrCreate_GeneratesCodeOnFirstUse() {
        InMemoryReaderCodeDao dao = new InMemoryReaderCodeDao();
        ReaderCodeService service = service(dao, MORNING);

        String code = service.getOrCreate(READER_ID);

        assertThat(code).hasSize(8).matches("[" + ReaderCodeService.ALPHABET + "]{8}");
        assertThat(dao.codeOf(READER_ID)).contains(code);
    }

    @Test
    @DisplayName("getOrCreate returns the stored code without creating another")
    void getOrCreate_ReturnsExistingCode() {
        InMemoryReaderCodeDao dao = new InMemoryReaderCodeDao();
        ReaderCodeService service = service(dao, MORNING);
        String first = service.getOrCreate(READER_ID);

        assertThat(service.getOrCreate(READER_ID)).isEqualTo(first);
        assertThat(dao.inserts).isEqualTo(1);
    }

    @Test
    @DisplayName("resolve trims, upper-cases and finds the owner")
    void resolve_NormalizesInputAndFindsOwner() {
        InMemoryReaderCodeDao dao = new InMemoryReaderCodeDao();
        dao.seed(READER_ID, "ABCD2345");
        ReaderCodeService service = service(dao, MORNING);

        assertThat(service.resolve("  abcd2345 ")).contains(READER_ID);
        assertThat(service.resolve("abcd234")).isEmpty();
        assertThat(service.resolve("   ")).isEmpty();
        assertThat(service.resolve(null)).isEmpty();
        assertThat(service.resolve("ZZZZ9999")).isEmpty();
    }

    @Test
    @DisplayName("change replaces the code once and records today's date")
    void change_ReplacesCodeOncePerDay() {
        InMemoryReaderCodeDao dao = new InMemoryReaderCodeDao();
        dao.seed(READER_ID, "ABCD2345");
        ReaderCodeService service = service(dao, MORNING);

        String changed = service.change(READER_ID);

        assertThat(changed).hasSize(8).isNotEqualTo("ABCD2345");
        assertThat(dao.codeOf(READER_ID)).contains(changed);
        assertThat(dao.changedOn(READER_ID)).contains(LocalDate.of(2026, 12, 17));
        assertThat(service.resolve("ABCD2345")).isEmpty();
        assertThat(service.resolve(changed)).contains(READER_ID);
    }

    @Test
    @DisplayName("a second change in the same day is rejected with a Vietnamese message")
    void change_TwiceInOneDay_IsRejected() {
        InMemoryReaderCodeDao dao = new InMemoryReaderCodeDao();
        dao.seed(READER_ID, "ABCD2345");
        ReaderCodeService service = service(dao, MORNING);
        service.change(READER_ID);

        assertThatThrownBy(() -> service.change(READER_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("Hôm nay");
    }

    @Test
    @DisplayName("a change on the next calendar day is allowed")
    void change_NextDay_IsAllowed() {
        InMemoryReaderCodeDao dao = new InMemoryReaderCodeDao();
        dao.seed(READER_ID, "ABCD2345");
        service(dao, MORNING).change(READER_ID);
        String nextDayCode = service(dao, Instant.parse("2026-12-18T02:00:00Z")).change(READER_ID);

        assertThat(nextDayCode).isNotBlank();
        assertThat(dao.changedOn(READER_ID)).contains(LocalDate.of(2026, 12, 18));
    }

    @Test
    @DisplayName("code collisions are retried before giving up")
    void getOrCreate_RetriesCollidingCode() {
        InMemoryReaderCodeDao dao = new InMemoryReaderCodeDao();
        dao.failInsertions = 1;
        ReaderCodeService service = service(dao, MORNING);

        String code = service.getOrCreate(READER_ID);

        assertThat(code).hasSize(8);
        assertThat(dao.inserts).isEqualTo(2);
    }

    @Test
    @DisplayName("change retries a taken replacement code")
    void change_RetriesTakenCode() {
        InMemoryReaderCodeDao dao = new InMemoryReaderCodeDao();
        dao.seed(READER_ID, "ABCD2345");
        dao.failUpdates = 1;
        ReaderCodeService service = service(dao, MORNING);

        String code = service.change(READER_ID);

        assertThat(code).hasSize(8).isNotEqualTo("ABCD2345");
        assertThat(dao.updates).isEqualTo(2);
    }

    @Test
    @DisplayName("blank reader id is rejected")
    void getOrCreate_BlankReader_IsRejected() {
        ReaderCodeService service = service(new InMemoryReaderCodeDao(), MORNING);

        assertThatThrownBy(() -> service.getOrCreate(" "))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("Mã độc giả");
    }

    private static ReaderCodeService service(ReaderCodeDao dao, Instant instant) {
        return new ReaderCodeService(dao, ClockProvider.of(Clock.fixed(instant, ZONE)));
    }

    private static final class InMemoryReaderCodeDao implements ReaderCodeDao {

        private final Map<String, String> codes = new HashMap<>();
        private final Map<String, LocalDate> changed = new HashMap<>();
        private final Set<String> taken = new HashSet<>();
        private int inserts;
        private int updates;
        private int failInsertions;
        private int failUpdates;

        void seed(String personId, String code) {
            codes.put(personId, code);
            taken.add(code);
        }

        @Override
        public Optional<String> codeOf(String personId) {
            return Optional.ofNullable(codes.get(personId));
        }

        @Override
        public Optional<String> personOf(String code) {
            return codes.entrySet().stream()
                    .filter(entry -> entry.getValue().equals(code))
                    .map(Map.Entry::getKey)
                    .findFirst();
        }

        @Override
        public Optional<LocalDate> changedOn(String personId) {
            return Optional.ofNullable(changed.get(personId));
        }

        @Override
        public boolean insert(String personId, String code) {
            inserts++;
            if (failInsertions > 0 || codes.containsKey(personId) || taken.contains(code)) {
                failInsertions = Math.max(0, failInsertions - 1);
                return false;
            }
            seed(personId, code);
            return true;
        }

        @Override
        public boolean updateCode(String personId, String code, LocalDate changedOn) {
            updates++;
            LocalDate last = changed.get(personId);
            if (failUpdates > 0 || !codes.containsKey(personId) || taken.contains(code)
                    || (last != null && !last.isBefore(changedOn))) {
                failUpdates = Math.max(0, failUpdates - 1);
                return false;
            }
            String old = codes.get(personId);
            taken.remove(old);
            seed(personId, code);
            changed.put(personId, changedOn);
            return true;
        }
    }
}
