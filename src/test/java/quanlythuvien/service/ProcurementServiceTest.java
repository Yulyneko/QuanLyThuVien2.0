package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import quanlythuvien.dao.CopyDao;
import quanlythuvien.dao.PurchaseOrderDao;
import quanlythuvien.dao.PurchaseOrderDao.BudgetRow;
import quanlythuvien.dao.PurchaseOrderDao.DraftOrder;
import quanlythuvien.dao.PurchaseOrderDao.Item;
import quanlythuvien.dao.PurchaseOrderDao.OrderRow;
import quanlythuvien.model.PurchaseItem;
import quanlythuvien.model.PurchaseState;
import quanlythuvien.model.Role;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Procurement rules: state machine, budget guard and receiving copies.
 */
@DisplayName("ProcurementService - mua sam, ngan sach va nhan hang")
class ProcurementServiceTest {

    private static final String ORDER_ID = "PO000001";
    private static final String SUPPLIER_ID = "SUP1";
    private static final String LIBRARIAN = "LIB1";
    private static final String ADMIN = "ADM1";
    private static final String DOC_ONE = "DOC1";
    private static final String DOC_TWO = "DOC2";
    private static final String SLOT = "Z1-K01-D02-O04";
    private static final String POLICY = "LP1";
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Instant NOW = Instant.parse("2026-12-10T03:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);
    private static final LocalDateTime CLOCK_NOW = LocalDateTime.of(2026, 12, 10, 10, 0);
    private static final int FISCAL_YEAR = 2026;
    private static final BigDecimal DOC_ONE_PRICE = new BigDecimal("50000.00");
    private static final BigDecimal DOC_TWO_PRICE = new BigDecimal("120000.00");
    private static final BigDecimal TOTAL = new BigDecimal("220000.00");
    private static final int FIRST_QUANTITY = 2;
    private static final int SECOND_QUANTITY = 1;
    private static final int COPY_COUNT = 3;

    private PurchaseOrderDao orderDao;
    private CopyDao copyDao;
    private Connection connection;
    private ProcurementService service;

    @BeforeEach
    void setUp() throws Exception {
        orderDao = mock(PurchaseOrderDao.class);
        copyDao = mock(CopyDao.class);
        connection = fakeConnection();
        AtomicInteger counter = new AtomicInteger();
        Supplier<String> barcodes = () -> String.format("BC%04d", counter.incrementAndGet());
        service = new ProcurementService(orderDao, copyDao,
                ClockProvider.of(Clock.fixed(NOW, ZONE)), barcodes);

        when(orderDao.inTransaction(any())).thenAnswer(invocation -> {
            PurchaseOrderDao.Work<?> work = invocation.getArgument(0);
            return work.run(connection);
        });
        when(orderDao.supplierExists(any(), any())).thenReturn(true);
        when(orderDao.committedCost(any(), anyInt(), any())).thenReturn(BigDecimal.ZERO);
        when(orderDao.loanPolicyOfDocument(any(), any())).thenReturn(Optional.of(POLICY));
        when(orderDao.documentType(any(), any())).thenReturn(Optional.of("BOOK"));
        when(orderDao.actorRole(connection, ADMIN)).thenReturn(Optional.of(Role.ADMIN));
    }

    @Test
    @DisplayName("DRAFT sang APPROVED truc tiep bi chan")
    void approve_FromDraft_Rejected() throws Exception {
        givenOrder(PurchaseState.DRAFT);

        assertThatThrownBy(() -> service.approve(ORDER_ID, ADMIN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("DRAFT")
                .hasMessageContaining("APPROVED");

        verify(orderDao, never()).markApproved(any(), any(), any(), any());
        verify(orderDao, never()).lockBudget(any(), anyInt());
    }

    @Test
    @DisplayName("chi ADMIN duoc duyet don mua, vai tro doc tu DB")
    void approve_NonAdmin_Rejected() throws Exception {
        when(orderDao.actorRole(connection, LIBRARIAN))
                .thenReturn(Optional.of(Role.LIBRARIAN));

        assertThatThrownBy(() -> service.approve(ORDER_ID, LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Chỉ quản trị viên được duyệt đơn mua");

        verify(orderDao, never()).markApproved(any(), any(), any(), any());
    }

    @Test
    @DisplayName("submit chi chap nhan tu DRAFT, approve chi chap nhan tu SUBMITTED")
    void submitAndApprove_OnlyFromTheRightState() throws Exception {
        givenOrder(PurchaseState.SUBMITTED);
        assertThatThrownBy(() -> service.submit(ORDER_ID, LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("SUBMITTED");

        givenOrder(PurchaseState.DRAFT);
        service.submit(ORDER_ID, LIBRARIAN);
        InOrder order = inOrder(orderDao);
        order.verify(orderDao).setAuditActor(connection, LIBRARIAN);
        order.verify(orderDao).markSubmitted(connection, ORDER_ID);

        givenOrder(PurchaseState.SUBMITTED);
        when(orderDao.lockBudget(connection, FISCAL_YEAR))
                .thenReturn(Optional.of(budget("B1", "1000000.00", "0.00")));
        service.approve(ORDER_ID, ADMIN);
        verify(orderDao).markApproved(connection, ORDER_ID, ADMIN, CLOCK_NOW);
    }

    @Test
    @DisplayName("approve vuot ngan sach hoac thieu ngan sach bi tu choi")
    void approve_BudgetGuard() throws Exception {
        givenOrder(PurchaseState.SUBMITTED);
        when(orderDao.lockBudget(connection, FISCAL_YEAR))
                .thenReturn(Optional.of(budget("B1", "100000.00", "0.00")));

        assertThatThrownBy(() -> service.approve(ORDER_ID, ADMIN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("ngân sách");
        verify(orderDao, never()).markApproved(any(), any(), any(), any());

        when(orderDao.lockBudget(connection, FISCAL_YEAR)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.approve(ORDER_ID, ADMIN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("ngân sách");
        verify(orderDao, never()).markApproved(any(), any(), any(), any());
    }

    @Test
    @DisplayName("approve dung bang ngan sach con lai duoc phep")
    void approve_ExactFit_Allowed() throws Exception {
        givenOrder(PurchaseState.SUBMITTED);
        when(orderDao.lockBudget(connection, FISCAL_YEAR))
                .thenReturn(Optional.of(budget("B1", "300000.00", "80000.00")));

        service.approve(ORDER_ID, ADMIN);

        verify(orderDao).markApproved(connection, ORDER_ID, ADMIN, CLOCK_NOW);
    }

    @Test
    @DisplayName("approve cong ca tien da cam ket cua don da duyet nhung chua nhan")
    void approve_CountsCommittedOrdersOfTheSameYear() throws Exception {
        givenOrder(PurchaseState.SUBMITTED);
        when(orderDao.lockBudget(connection, FISCAL_YEAR))
                .thenReturn(Optional.of(budget("B1", "300000.00", "0.00")));
        when(orderDao.committedCost(connection, FISCAL_YEAR, ORDER_ID))
                .thenReturn(new BigDecimal("200000.00"));

        assertThatThrownBy(() -> service.approve(ORDER_ID, ADMIN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("cam kết");

        verify(orderDao, never()).markApproved(any(), any(), any(), any());
    }

    @Test
    @DisplayName("receive tao dung so ban sao, barcode duy nhat va cong ngan sach")
    void receive_CreatesCopiesAndDebitsBudget() throws Exception {
        givenOrder(PurchaseState.APPROVED);
        when(orderDao.items(connection, ORDER_ID)).thenReturn(items());
        when(orderDao.lockBudget(connection, FISCAL_YEAR))
                .thenReturn(Optional.of(budget("B1", "1000000.00", "50000.00")));
        when(orderDao.lockSlotWithRoom(connection, POLICY)).thenReturn(Optional.of(SLOT));

        service.receive(ORDER_ID, LIBRARIAN);

        ArgumentCaptor<String> barcodes = ArgumentCaptor.forClass(String.class);
        verify(copyDao, times(COPY_COUNT))
                .addCopy(eq(connection), any(), barcodes.capture(), eq(SLOT));
        assertThat(barcodes.getAllValues()).doesNotHaveDuplicates();

        verify(copyDao).addCopy(connection, DOC_ONE, "BC0001", SLOT);
        verify(copyDao).addCopy(connection, DOC_ONE, "BC0002", SLOT);
        verify(copyDao).addCopy(connection, DOC_TWO, "BC0003", SLOT);
        verify(orderDao).markReceived(connection, ORDER_ID, CLOCK_NOW);
        verify(orderDao).addSpent(connection, "B1", TOTAL);

        InOrder order = inOrder(orderDao);
        order.verify(orderDao).setAuditActor(connection, LIBRARIAN);
        order.verify(orderDao).markReceived(connection, ORDER_ID, CLOCK_NOW);
        order.verify(orderDao).addSpent(connection, "B1", TOTAL);
    }

    @Test
    @DisplayName("het o ke thi ca transaction nhan hang that bai")
    void receive_NoSlotLeft_AbortsWholeTransaction() throws Exception {
        givenOrder(PurchaseState.APPROVED);
        when(orderDao.items(connection, ORDER_ID)).thenReturn(items());
        when(orderDao.lockBudget(connection, FISCAL_YEAR))
                .thenReturn(Optional.of(budget("B1", "1000000.00", "0.00")));
        when(orderDao.lockSlotWithRoom(connection, POLICY))
                .thenReturn(Optional.of(SLOT), Optional.empty());

        assertThatThrownBy(() -> service.receive(ORDER_ID, LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("ô kệ");

        verify(copyDao, times(1)).addCopy(eq(connection), any(), any(), eq(SLOT));
        verify(orderDao, never()).markReceived(any(), any(), any());
        verify(orderDao, never()).addSpent(any(), any(), any());
    }

    @Test
    @DisplayName("khong huy duoc sau RECEIVED va phai co ly do")
    void cancel_Guards() throws Exception {
        givenOrder(PurchaseState.RECEIVED);
        assertThatThrownBy(() -> service.cancel(ORDER_ID, "Nhà cung cấp giao trễ", LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("RECEIVED");
        verify(orderDao, never()).markCancelled(any(), any(), any());

        givenOrder(PurchaseState.DRAFT);
        assertThatThrownBy(() -> service.cancel(ORDER_ID, "   ", LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("Lý do");
        verify(orderDao, never()).markCancelled(any(), any(), any());

        givenOrder(PurchaseState.APPROVED);
        service.cancel(ORDER_ID, "Nhà cung cấp giao trễ", LIBRARIAN);
        verify(orderDao).markCancelled(connection, ORDER_ID, "Nhà cung cấp giao trễ");
    }

    @Test
    @DisplayName("createDraft tu choi dong thieu document_id va tinh dung tong tien")
    void createDraft_RequiresDocumentAndSumsTotal() throws Exception {
        assertThatThrownBy(() -> service.createDraft(SUPPLIER_ID,
                List.of(new Item(null, FIRST_QUANTITY, DOC_ONE_PRICE)), LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("tài liệu");
        verify(orderDao, never()).insertOrder(any(), any());

        when(orderDao.documentTitle(connection, DOC_ONE)).thenReturn(Optional.of("Lập trình Java"));
        when(orderDao.documentTitle(connection, DOC_TWO)).thenReturn(Optional.of("Cơ sở dữ liệu"));
        when(orderDao.insertOrder(eq(connection), any())).thenReturn(ORDER_ID);

        String id = service.createDraft(SUPPLIER_ID, draftItems(), LIBRARIAN);

        assertThat(id).isEqualTo(ORDER_ID);
        ArgumentCaptor<DraftOrder> draft = ArgumentCaptor.forClass(DraftOrder.class);
        verify(orderDao).insertOrder(eq(connection), draft.capture());
        assertThat(draft.getValue().orderDate()).isEqualTo(TODAY);
        assertThat(draft.getValue().totalCost()).isEqualByComparingTo(TOTAL);
        assertThat(draft.getValue().createdBy()).isEqualTo(LIBRARIAN);
        verify(orderDao).insertItem(connection, ORDER_ID,
                new Item(DOC_ONE, FIRST_QUANTITY, DOC_ONE_PRICE), "Lập trình Java");
        verify(orderDao).insertItem(connection, ORDER_ID,
                new Item(DOC_TWO, SECOND_QUANTITY, DOC_TWO_PRICE), "Cơ sở dữ liệu");
    }

    @Test
    @DisplayName("createDraft tu choi tai lieu khong ton tai")
    void createDraft_UnknownDocument_Rejected() throws Exception {
        when(orderDao.documentTitle(connection, DOC_ONE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createDraft(SUPPLIER_ID,
                List.of(new Item(DOC_ONE, FIRST_QUANTITY, DOC_ONE_PRICE)), LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("Không tìm thấy tài liệu");
        verify(orderDao, never()).insertOrder(any(), any());
    }

    @Test
    @DisplayName("createDraft tu choi mua ban sao vat ly cho ebook")
    void createDraft_WithEbook_Rejected() throws Exception {
        when(orderDao.documentTitle(connection, DOC_ONE)).thenReturn(Optional.of("Ebook Java"));
        when(orderDao.documentType(connection, DOC_ONE)).thenReturn(Optional.of("EBOOK"));

        assertThatThrownBy(() -> service.createDraft(SUPPLIER_ID,
                List.of(new Item(DOC_ONE, FIRST_QUANTITY, DOC_ONE_PRICE)), LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Ebook không có bản sao vật lý");
        verify(orderDao, never()).insertOrder(any(), any());
    }

    @Test
    @DisplayName("receive tu choi nhan hang neu tai lieu la ebook")
    void receive_WithEbook_Rejected() throws Exception {
        givenOrder(PurchaseState.APPROVED);
        when(orderDao.items(connection, ORDER_ID)).thenReturn(items());
        when(orderDao.lockBudget(connection, FISCAL_YEAR))
                .thenReturn(Optional.of(budget("B1", "1000000.00", "0.00")));
        when(orderDao.documentType(connection, DOC_ONE)).thenReturn(Optional.of("EBOOK"));

        assertThatThrownBy(() -> service.receive(ORDER_ID, LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Ebook không có bản sao vật lý");
        verify(copyDao, never()).addCopy(any(), any(), any(), any());
        verify(orderDao, never()).markReceived(any(), any(), any());
    }

    @Test
    @DisplayName("createDraft tu choi nha cung cap khong ton tai")
    void createDraft_UnknownSupplier_Rejected() throws Exception {
        when(orderDao.supplierExists(connection, SUPPLIER_ID)).thenReturn(false);

        assertThatThrownBy(() -> service.createDraft(SUPPLIER_ID, draftItems(), LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("nhà cung cấp");
        verify(orderDao, never()).insertOrder(any(), any());
    }

    @Test
    @DisplayName("createDraft tu choi don gia qua 2 chu so thap phan")
    void createDraft_PriceScale_Rejected() throws Exception {
        when(orderDao.documentTitle(connection, DOC_ONE)).thenReturn(Optional.of("Lập trình Java"));

        assertThatThrownBy(() -> service.createDraft(SUPPLIER_ID,
                List.of(new Item(DOC_ONE, FIRST_QUANTITY, new BigDecimal("1000.999"))),
                LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("chữ số thập phân");
        verify(orderDao, never()).insertOrder(any(), any());
    }

    @Test
    @DisplayName("createDraft tu choi don gia vuot tran DECIMAL(10,2)")
    void createDraft_PriceAboveCap_Rejected() throws Exception {
        assertThatThrownBy(() -> service.createDraft(SUPPLIER_ID,
                List.of(new Item(DOC_ONE, FIRST_QUANTITY, new BigDecimal("100000000.00"))),
                LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("Đơn giá");
        verify(orderDao, never()).insertOrder(any(), any());
    }

    @Test
    @DisplayName("createDraft tu choi so luong vuot 9999")
    void createDraft_QuantityAboveCap_Rejected() throws Exception {
        assertThatThrownBy(() -> service.createDraft(SUPPLIER_ID,
                List.of(new Item(DOC_ONE, 10000, DOC_ONE_PRICE)), LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("Số lượng");
        verify(orderDao, never()).insertOrder(any(), any());
    }

    @Test
    @DisplayName("createDraft chap nhan dung tran don gia 99.999.999,99")
    void createDraft_PriceAtCap_Accepted() throws Exception {
        when(orderDao.documentTitle(connection, DOC_ONE)).thenReturn(Optional.of("Lập trình Java"));
        when(orderDao.insertOrder(eq(connection), any())).thenReturn(ORDER_ID);

        BigDecimal maxPrice = new BigDecimal("99999999.99");
        String id = service.createDraft(SUPPLIER_ID,
                List.of(new Item(DOC_ONE, 1, maxPrice)), LIBRARIAN);

        assertThat(id).isEqualTo(ORDER_ID);
        verify(orderDao).insertItem(connection, ORDER_ID, new Item(DOC_ONE, 1, maxPrice),
                "Lập trình Java");
    }

    @Test
    @DisplayName("createDraft chap nhan dung tran so luong 9999")
    void createDraft_QuantityAtCap_Accepted() throws Exception {
        when(orderDao.documentTitle(connection, DOC_ONE)).thenReturn(Optional.of("Lập trình Java"));
        when(orderDao.insertOrder(eq(connection), any())).thenReturn(ORDER_ID);

        String id = service.createDraft(SUPPLIER_ID,
                List.of(new Item(DOC_ONE, 9999, DOC_ONE_PRICE)), LIBRARIAN);

        assertThat(id).isEqualTo(ORDER_ID);
        verify(orderDao).insertItem(connection, ORDER_ID,
                new Item(DOC_ONE, 9999, DOC_ONE_PRICE), "Lập trình Java");
    }

    @Test
    @DisplayName("approve va cancel dat audit actor truoc khi doi trang thai")
    void statusChanges_SetAuditActorFirst() throws Exception {
        givenOrder(PurchaseState.SUBMITTED);
        when(orderDao.lockBudget(connection, FISCAL_YEAR))
                .thenReturn(Optional.of(budget("B1", "1000000.00", "0.00")));
        service.approve(ORDER_ID, ADMIN);

        InOrder approveOrder = inOrder(orderDao);
        approveOrder.verify(orderDao).setAuditActor(connection, ADMIN);
        approveOrder.verify(orderDao).markApproved(connection, ORDER_ID, ADMIN, CLOCK_NOW);

        givenOrder(PurchaseState.DRAFT);
        service.cancel(ORDER_ID, "Nhà cung cấp giao trễ", ADMIN);

        InOrder cancelOrder = inOrder(orderDao);
        cancelOrder.verify(orderDao).setAuditActor(connection, ADMIN);
        cancelOrder.verify(orderDao).markCancelled(connection, ORDER_ID, "Nhà cung cấp giao trễ");
    }

    @Test
    @DisplayName("thieu nguoi thuc hien thi tu choi truoc khi cham database")
    void submit_MissingActor_Rejected() throws Exception {
        assertThatThrownBy(() -> service.submit(ORDER_ID, "  "))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("người thực hiện");
        verify(orderDao, never()).inTransaction(any());
    }

    private void givenOrder(PurchaseState state) throws Exception {
        when(orderDao.lockOrder(connection, ORDER_ID))
                .thenReturn(Optional.of(new OrderRow(ORDER_ID, SUPPLIER_ID, TODAY, state, TOTAL)));
    }

    private static List<PurchaseItem> items() {
        return List.of(
                new PurchaseItem("POI1", DOC_ONE, "Lập trình Java", FIRST_QUANTITY, DOC_ONE_PRICE),
                new PurchaseItem("POI2", DOC_TWO, "Cơ sở dữ liệu", SECOND_QUANTITY, DOC_TWO_PRICE));
    }

    private static List<Item> draftItems() {
        return List.of(
                new Item(DOC_ONE, FIRST_QUANTITY, DOC_ONE_PRICE),
                new Item(DOC_TWO, SECOND_QUANTITY, DOC_TWO_PRICE));
    }

    private static BudgetRow budget(String id, String total, String spent) {
        return new BudgetRow(id, new BigDecimal(total), new BigDecimal(spent));
    }

    private static Connection fakeConnection() {
        return (Connection) Proxy.newProxyInstance(
                ProcurementServiceTest.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("toString".equals(name)) {
                        return "test-connection";
                    }
                    if ("hashCode".equals(name)) {
                        return System.identityHashCode(proxy);
                    }
                    if ("equals".equals(name)) {
                        return proxy == args[0];
                    }
                    Class<?> type = method.getReturnType();
                    if (type == boolean.class) {
                        return false;
                    }
                    if (type == int.class) {
                        return 0;
                    }
                    if (type == long.class) {
                        return 0L;
                    }
                    return null;
                });
    }
}
