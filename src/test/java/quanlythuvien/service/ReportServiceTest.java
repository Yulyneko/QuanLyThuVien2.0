package quanlythuvien.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.ReportDao;
import quanlythuvien.dao.ReportDao.ActiveReader;
import quanlythuvien.dao.ReportDao.InventoryRow;
import quanlythuvien.dao.ReportDao.OverdueLoan;
import quanlythuvien.dao.ReportDao.TopBook;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.Page;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Report rules: the service owns the clock, clamps limits and paginates the
 * overdue and top-book lists without letting returned loans leak in.
 */
@DisplayName("ReportService - bao cao muon tra va ton kho")
class ReportServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Instant NOW = Instant.parse("2026-12-11T05:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);
    private static final ClockProvider CLOCK = ClockProvider.of(Clock.fixed(NOW, ZONE));

    private ReportDao reportDao;
    private ReportService service;

    @BeforeEach
    void setUp() {
        reportDao = mock(ReportDao.class);
        service = new ReportService(reportDao, CLOCK);
    }

    @Test
    @DisplayName("trang vuot qua tong so trang thi kep ve trang cuoi")
    void pageBeyondLast_ClampsToLastPage() {
        List<TopBook> rows = java.util.stream.IntStream.rangeClosed(1, 25)
                .mapToObj(index -> new TopBook("D" + index, "T" + index, "BOOK", index))
                .toList();
        List<TopBook> lastPage = rows.subList(20, 25);
        when(reportDao.countTopBooks()).thenReturn(25L);
        when(reportDao.topBooksPage(20, 20)).thenReturn(lastPage);

        Page<TopBook> page = service.topBooksPage(999, 20);

        assertThat(page.page()).isEqualTo(2);
        assertThat(page.items()).containsExactlyElementsOf(lastPage);
        assertThat(page.total()).isEqualTo(25);
        verify(reportDao).topBooksPage(20, 20);
    }

    @Test
    @DisplayName("bao cao rong khong goi truy van trang")
    void topBooksPage_EmptyReport_SkipsPageQuery() {
        when(reportDao.countTopBooks()).thenReturn(0L);

        Page<TopBook> page = service.topBooksPage(3, 10);

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.total()).isZero();
        assertThat(page.items()).isEmpty();
        verify(reportDao, never()).topBooksPage(anyInt(), anyInt());
    }

    @Test
    @DisplayName("overdue chi giu phieu chua tra va da qua han theo dong ho")
    void overdue_KeepsOnlyStillBorrowedRowsBeforeToday() {
        OverdueLoan late = new OverdueLoan("L1", "R1", "An", "C001", "Java", "B001",
                TODAY.minusDays(2), LoanStatus.BORROWED, 2);
        OverdueLoan markedOverdue = new OverdueLoan("L2", "R2", "Bình", "C002", "SQL", "B002",
                TODAY.minusDays(1), LoanStatus.OVERDUE, 1);
        OverdueLoan dueToday = new OverdueLoan("L3", "R3", "Chi", "C003", "UML", "B003",
                TODAY, LoanStatus.BORROWED, 0);
        OverdueLoan returned = new OverdueLoan("L4", "R4", "Dũng", "C004", "Java", "B004",
                TODAY.minusDays(5), LoanStatus.RETURNED, 5);
        OverdueLoan pending = new OverdueLoan("L5", "R5", "Em", "C005", "Java", "B005",
                TODAY.minusDays(3), LoanStatus.PENDING_INSPECTION, 3);
        when(reportDao.overdue(TODAY))
                .thenReturn(List.of(late, markedOverdue, dueToday, returned, pending));

        assertThat(service.overdue()).containsExactly(late, markedOverdue);
        verify(reportDao).overdue(TODAY);
    }

    @Test
    @DisplayName("topBooks chan limit trong khoang 1..MAX_LIMIT")
    void topBooks_ClampsLimit() {
        when(reportDao.topBooks(anyInt())).thenReturn(List.of());

        service.topBooks(0);
        service.topBooks(1000);

        verify(reportDao).topBooks(1);
        verify(reportDao).topBooks(ReportService.MAX_LIMIT);
    }

    @Test
    @DisplayName("topBooks giu thu tu DAO tra ve")
    void topBooks_PreservesDaoOrder() {
        TopBook first = new TopBook("D1", "Java", "BOOK", 20L);
        TopBook second = new TopBook("D2", "SQL", "BOOK", 10L);
        when(reportDao.topBooks(5)).thenReturn(List.of(first, second));

        assertThat(service.topBooks(5)).containsExactly(first, second);
    }

    @Test
    @DisplayName("topBooksPage lay trang tu DAO theo offset va giu thu tu")
    void topBooksPage_SlicesInOrder() {
        List<TopBook> rows = List.of(
                new TopBook("D1", "A", "BOOK", 4L),
                new TopBook("D2", "B", "BOOK", 3L),
                new TopBook("D3", "C", "BOOK", 2L));
        when(reportDao.countTopBooks()).thenReturn(3L);
        when(reportDao.topBooksPage(2, 2)).thenReturn(List.of(rows.get(2)));

        Page<TopBook> page = service.topBooksPage(2, 2);

        assertThat(page.page()).isEqualTo(2);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.total()).isEqualTo(3);
        assertThat(page.items()).containsExactly(rows.get(2));
    }

    @Test
    @DisplayName("overduePage dem tong va lay trang tu DAO theo offset")
    void overduePage_SlicesWithTotal() {
        OverdueLoan first = new OverdueLoan("L1", "R1", "An", "C001", "Java", "B001",
                TODAY.minusDays(4), LoanStatus.BORROWED, 4);
        OverdueLoan second = new OverdueLoan("L2", "R2", "Bình", "C002", "SQL", "B002",
                TODAY.minusDays(3), LoanStatus.BORROWED, 3);
        when(reportDao.countOverdue(TODAY)).thenReturn(2L);
        when(reportDao.overduePage(TODAY, 1, 0)).thenReturn(List.of(first));

        Page<OverdueLoan> page = service.overduePage(1, 1);

        assertThat(page.total()).isEqualTo(2);
        assertThat(page.items()).containsExactly(first);
        verify(reportDao).overduePage(TODAY, 1, 0);
        verify(reportDao, never()).overdue(TODAY);
    }

    @Test
    @DisplayName("activeReaders va inventory chuyen tiep DAO")
    void activeReadersAndInventory_Delegate() {
        ActiveReader reader = new ActiveReader("R1", "An", "C001", 7L);
        InventoryRow row = new InventoryRow("D1", "Java", "BOOK", 3L, 2L, 1L);
        when(reportDao.activeReaders(5)).thenReturn(List.of(reader));
        when(reportDao.inventory()).thenReturn(List.of(row));

        assertThat(service.activeReaders(5)).containsExactly(reader);
        assertThat(service.inventory()).containsExactly(row);
    }
}
