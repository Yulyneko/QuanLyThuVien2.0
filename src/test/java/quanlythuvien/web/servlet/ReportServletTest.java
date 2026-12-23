package quanlythuvien.web.servlet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.ReportDao;
import quanlythuvien.dao.ReportDao.OverdueLoan;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.service.ClockProvider;
import quanlythuvien.service.ReportService;

import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Report servlet routing, CSV download and escaping with a fake DAO.
 */
@DisplayName("ReportServlet - dinh tuyen bao cao va xuat CSV")
class ReportServletTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Instant NOW = Instant.parse("2026-12-11T05:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);
    private static final ClockProvider CLOCK = ClockProvider.of(Clock.fixed(NOW, ZONE));

    private ReportDao reportDao;
    private ReportService reportService;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private RequestDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        reportDao = mock(ReportDao.class);
        reportService = new ReportService(reportDao, CLOCK);
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        dispatcher = mock(RequestDispatcher.class);
    }

    @Test
    @DisplayName("index cong bo so lieu tong hop va forward")
    void index_SetsSummaryAttributes() throws Exception {
        when(request.getPathInfo()).thenReturn(null);
        when(request.getRequestDispatcher("/WEB-INF/views/report/index.jsp")).thenReturn(dispatcher);
        when(reportDao.overdue(TODAY)).thenReturn(List.of());
        when(reportDao.topBooks(5)).thenReturn(List.of());
        when(reportDao.activeReaders(5)).thenReturn(List.of());

        new StubReportServlet(reportService).doGet(request, response);

        verify(request).setAttribute("overdueCount", 0L);
        verify(request).setAttribute("topBooks", List.of());
        verify(request).setAttribute("activeReaders", List.of());
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("overdue tren 1 trang forward dung view va totalPages")
    void overdue_ForwardsPagedResult() throws Exception {
        OverdueLoan row = new OverdueLoan("L1", "R1", "An", "C001", "Java", "B001",
                TODAY.minusDays(2), LoanStatus.BORROWED, 2);
        when(request.getPathInfo()).thenReturn("/overdue");
        when(request.getRequestDispatcher("/WEB-INF/views/report/overdue.jsp")).thenReturn(dispatcher);
        when(reportDao.countOverdue(TODAY)).thenReturn(1L);
        when(reportDao.overduePage(TODAY, ReportService.DEFAULT_PAGE_SIZE, 0))
                .thenReturn(List.of(row));

        new StubReportServlet(reportService).doGet(request, response);

        verify(request).setAttribute("totalPages", 1);
        verify(request).setAttribute("result",
                new quanlythuvien.model.Page<>(List.of(row), 1, ReportService.DEFAULT_PAGE_SIZE, 1));
        verify(dispatcher).forward(request, response);
    }

    @Test
    @DisplayName("format=csv tai file va thoat ky tu dac biet")
    void overdue_WithCsvFormat_WritesEscapedDownload() throws Exception {
        OverdueLoan row = new OverdueLoan("L1", "R1", "An, \"B\"", "C001", "Java", "B001",
                TODAY.minusDays(2), LoanStatus.BORROWED, 2);
        when(request.getPathInfo()).thenReturn("/overdue");
        when(request.getParameter("format")).thenReturn("csv");
        when(reportDao.overdue(TODAY)).thenReturn(List.of(row));
        StringWriter body = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(body, true));

        new StubReportServlet(reportService).doGet(request, response);

        verify(response).setContentType("text/csv;charset=UTF-8");
        verify(response).setHeader("Content-Disposition", "attachment; filename=\"overdue.csv\"");
        assertThat(body.toString()).contains("\"An, \"\"B\"\"\"");
        assertThat(body.toString()).contains("L1");
    }

    @Test
    @DisplayName("csv top-books khong co limit thi xuat toi da MAX_LIMIT dong")
    void topBooksCsv_WithoutLimit_ExportsMaxLimit() throws Exception {
        when(request.getPathInfo()).thenReturn("/top-books");
        when(request.getParameter("format")).thenReturn("csv");
        when(request.getParameter("limit")).thenReturn(null);
        when(reportDao.topBooks(ReportService.MAX_LIMIT)).thenReturn(List.of());
        when(response.getWriter()).thenReturn(new PrintWriter(new StringWriter(), true));

        new StubReportServlet(reportService).doGet(request, response);

        verify(reportDao).topBooks(ReportService.MAX_LIMIT);
    }

    @Test
    @DisplayName("csv o trang index tra 404 thay vi file rong")
    void indexCsv_SendsNotFound() throws Exception {
        when(request.getPathInfo()).thenReturn(null);
        when(request.getParameter("format")).thenReturn("csv");

        new StubReportServlet(reportService).doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    @Test
    @DisplayName("csvField vo hieu hoa cong thuc Excel")
    void csvField_NeutralisesFormula() {
        assertThat(ReportCsv.csvField("=SUM(A1)")).isEqualTo("'=SUM(A1)");
        assertThat(ReportCsv.csvField("+1")).isEqualTo("'+1");
        assertThat(ReportCsv.csvField("@x")).isEqualTo("'@x");
        assertThat(ReportCsv.csvField("-1")).isEqualTo("'-1");
    }

    @Test
    @DisplayName("csvField boc truong co dau phay, ngoac kep, xuong dong")
    void csvField_EscapesSpecialCharacters() {
        assertThat(ReportCsv.csvField("plain")).isEqualTo("plain");
        assertThat(ReportCsv.csvField("a,b")).isEqualTo("\"a,b\"");
        assertThat(ReportCsv.csvField("a\"b")).isEqualTo("\"a\"\"b\"");
        assertThat(ReportCsv.csvField("a\nb")).isEqualTo("\"a\nb\"");
        assertThat(ReportCsv.csvField(null)).isEmpty();
    }

    @Test
    @DisplayName("cac dong bao cao co getter de JSP EL doc duoc")
    void reportRows_ExposeBeanProperties() throws Exception {
        assertThat(propertyNames(quanlythuvien.dao.ReportDao.TopBook.class))
                .contains("documentId", "title", "docType", "loanCount");
        assertThat(propertyNames(quanlythuvien.dao.ReportDao.OverdueLoan.class))
                .contains("loanId", "readerId", "readerName", "cardNumber", "barcode",
                        "dueDate", "status", "daysLate");
        assertThat(propertyNames(quanlythuvien.dao.ReportDao.ActiveReader.class))
                .contains("readerId", "fullName", "cardNumber", "loanCount");
        assertThat(propertyNames(quanlythuvien.dao.ReportDao.InventoryRow.class))
                .contains("documentId", "totalCopies", "availableCopies", "onLoanCopies");
    }

    private static java.util.Set<String> propertyNames(Class<?> type) throws Exception {
        java.util.Set<String> names = new java.util.HashSet<>();
        for (java.beans.PropertyDescriptor descriptor
                : java.beans.Introspector.getBeanInfo(type).getPropertyDescriptors()) {
            names.add(descriptor.getName());
        }
        return names;
    }

    @Test
    @DisplayName("duong dan la khong ton tai tra 404")
    void unknownPath_SendsNotFound() throws Exception {
        when(request.getPathInfo()).thenReturn("/unknown");

        new StubReportServlet(reportService).doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private static final class StubReportServlet extends ReportServlet {
        private static final long serialVersionUID = 1L;
        private final transient ReportService service;

        StubReportServlet(ReportService service) {
            this.service = service;
        }

        @Override
        protected ReportService reportService() {
            return service;
        }
    }
}
