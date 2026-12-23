package quanlythuvien.service;

import quanlythuvien.dao.CopyDao;
import quanlythuvien.dao.PurchaseOrderDao;
import quanlythuvien.dao.PurchaseOrderDao.BudgetRow;
import quanlythuvien.dao.PurchaseOrderDao.DraftOrder;
import quanlythuvien.dao.PurchaseOrderDao.Item;
import quanlythuvien.dao.PurchaseOrderDao.OrderRow;
import quanlythuvien.model.Page;
import quanlythuvien.model.PurchaseItem;
import quanlythuvien.model.PurchaseOrder;
import quanlythuvien.model.PurchaseState;
import quanlythuvien.service.doctype.DocumentType;
import quanlythuvien.service.doctype.DocumentTypes;
import quanlythuvien.util.Barcodes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Purchase orders and stock receiving (TV4).
 * <p>
 * The lifecycle is {@code DRAFT → SUBMITTED → APPROVED → RECEIVED}, and a
 * cancellation is allowed until the goods arrive (R42). Approval locks the
 * budget of the order year and rejects an overspend; receiving creates one
 * copy per ordered unit and debits the budget in the same transaction (R41).
 * Every transition sets {@code @audit_actor} on the transaction connection so
 * the schema trigger records the real person (R40).
 * </p>
 */
public class ProcurementService {

    /** Page size used by the purchase screens. */
    public static final int DEFAULT_PAGE_SIZE = 20;

    private static final int MONEY_SCALE = 2;
    private static final int MAX_REASON_LENGTH = 255;
    private static final int MIN_QUANTITY = 0;
    private static final int MAX_QUANTITY = 9999;
    private static final int MIN_PRICE = 0;
    private static final BigDecimal MAX_UNIT_PRICE = new BigDecimal("99999999.99");
    private static final BigDecimal MAX_TOTAL = new BigDecimal("9999999999.99");
    private static final String MISSING_ACTOR = "Thiếu người thực hiện thao tác";
    private static final String MISSING_ORDER = "Không tìm thấy đơn mua";

    private final PurchaseOrderDao orderDao;
    private final CopyDao copyDao;
    private final ClockProvider clock;
    private final Supplier<String> barcodes;

    /**
     * Creates the service.
     *
     * @param orderDao purchase order persistence
     * @param copyDao  physical copy persistence
     * @param clock    clock used for order, approval and receiving dates
     */
    public ProcurementService(PurchaseOrderDao orderDao, CopyDao copyDao, ClockProvider clock) {
        this(orderDao, copyDao, clock, Barcodes::next);
    }

    /**
     * Creates the service with an explicit barcode source, used by tests.
     *
     * @param orderDao purchase order persistence
     * @param copyDao  physical copy persistence
     * @param clock    clock used for order, approval and receiving dates
     * @param barcodes barcode generator
     */
    ProcurementService(PurchaseOrderDao orderDao, CopyDao copyDao, ClockProvider clock,
                       Supplier<String> barcodes) {
        this.orderDao = Objects.requireNonNull(orderDao, "orderDao");
        this.copyDao = Objects.requireNonNull(copyDao, "copyDao");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.barcodes = Objects.requireNonNull(barcodes, "barcodes");
    }

    /**
     * Creates a draft order with its lines.
     *
     * @param supplierId supplier primary key
     * @param items      at least one line, each with an existing document
     * @return the generated order id
     * @throws LibraryException when a line is invalid or a document is missing
     */
    public String createDraft(String supplierId, List<Item> items) {
        return createDraft(supplierId, items, null);
    }

    /**
     * Creates a draft order and records its author.
     *
     * @param supplierId supplier primary key
     * @param items      at least one line, each with an existing document
     * @param actorId    librarian drafting the order, may be {@code null}
     * @return the generated order id
     * @throws LibraryException when a line is invalid or a document is missing
     */
    public String createDraft(String supplierId, List<Item> items, String actorId) {
        String supplier = requiredText(supplierId, "Nhà cung cấp không được để trống");
        List<Item> lines = validated(items);
        BigDecimal total = totalOf(lines);
        String creator = optionalText(actorId);
        return orderDao.inTransaction(connection -> {
            if (!orderDao.supplierExists(connection, supplier)) {
                throw new LibraryException("Không tìm thấy nhà cung cấp " + supplier);
            }
            List<String> titles = new ArrayList<>(lines.size());
            for (Item line : lines) {
                String title = orderDao.documentTitle(connection, line.documentId())
                        .orElseThrow(() -> new LibraryException(
                                "Không tìm thấy tài liệu " + line.documentId()));
                requirePhysicalDocument(connection, line.documentId());
                titles.add(title);
            }
            String orderId = orderDao.insertOrder(connection,
                    new DraftOrder(supplier, clock.today(), total, creator));
            for (int index = 0; index < lines.size(); index++) {
                orderDao.insertItem(connection, orderId, lines.get(index), titles.get(index));
            }
            return orderId;
        });
    }

    /**
     * Moves a draft to {@code SUBMITTED}.
     *
     * @param id      order primary key
     * @param actorId librarian performing the action
     * @throws LibraryException when the transition is not allowed
     */
    public void submit(String id, String actorId) {
        String orderId = requiredText(id, "Mã đơn mua không được để trống");
        String actor = requiredText(actorId, MISSING_ACTOR);
        orderDao.inTransaction(connection -> {
            OrderRow order = lockedOrder(connection, orderId);
            requireTransition(order.status(), PurchaseState.SUBMITTED);
            orderDao.setAuditActor(connection, actor);
            orderDao.markSubmitted(connection, orderId);
            return null;
        });
    }

    /**
     * Approves a submitted order after checking the yearly budget.
     *
     * @param id      order primary key
     * @param actorId admin approving the order
     * @throws LibraryException when the transition is not allowed or the cost
     *                          would exceed the budget of the order year
     */
    public void approve(String id, String actorId) {
        String orderId = requiredText(id, "Mã đơn mua không được để trống");
        String actor = requiredText(actorId, MISSING_ACTOR);
        orderDao.inTransaction(connection -> {
            ProcurementRules.requireAdmin(orderDao.actorRole(connection, actor));
            OrderRow order = lockedOrder(connection, orderId);
            requireTransition(order.status(), PurchaseState.APPROVED);
            requireBudget(connection, order);
            orderDao.setAuditActor(connection, actor);
            orderDao.markApproved(connection, orderId, actor, clock.localDateTime());
            return null;
        });
    }

    /**
     * Receives an approved order: creates one copy per ordered unit and adds
     * the order total to the spent amount of the order-year budget.
     *
     * @param id      order primary key
     * @param actorId librarian receiving the goods
     * @throws LibraryException when the order is not approved, a slot is full
     *                          or the year has no budget row
     */
    public void receive(String id, String actorId) {
        String orderId = requiredText(id, "Mã đơn mua không được để trống");
        String actor = requiredText(actorId, MISSING_ACTOR);
        orderDao.inTransaction(connection -> {
            OrderRow order = lockedOrder(connection, orderId);
            requireTransition(order.status(), PurchaseState.RECEIVED);
            BudgetRow budget = requireBudget(connection, order);
            createCopies(connection, orderId);
            orderDao.setAuditActor(connection, actor);
            orderDao.markReceived(connection, orderId, clock.localDateTime());
            orderDao.addSpent(connection, budget.id(), order.totalCost());
            return null;
        });
    }

    /**
     * Cancels an order with a mandatory reason.
     *
     * @param id      order primary key
     * @param reason  reason shown on the order detail
     * @param actorId librarian performing the action
     * @throws LibraryException when the reason is blank or the order was
     *                          already received
     */
    public void cancel(String id, String reason, String actorId) {
        String orderId = requiredText(id, "Mã đơn mua không được để trống");
        String actor = requiredText(actorId, MISSING_ACTOR);
        String cancellationReason = requiredText(reason, "Lý do huỷ không được để trống");
        if (cancellationReason.length() > MAX_REASON_LENGTH) {
            throw new LibraryException("Lý do huỷ không được vượt quá "
                    + MAX_REASON_LENGTH + " ký tự");
        }
        orderDao.inTransaction(connection -> {
            OrderRow order = lockedOrder(connection, orderId);
            requireTransition(order.status(), PurchaseState.CANCELLED);
            orderDao.setAuditActor(connection, actor);
            orderDao.markCancelled(connection, orderId, cancellationReason);
            return null;
        });
    }

    /**
     * One page of orders for the list screens.
     *
     * @param status state filter, {@code null} for every state
     * @param page   1-based page number
     * @param size   requested page size
     * @return page of orders
     */
    public Page<PurchaseOrder> page(PurchaseState status, int page, int size) {
        int pageSize = size > 0 ? size : DEFAULT_PAGE_SIZE;
        return orderDao.page(status, Math.max(page, 1), pageSize);
    }

    /**
     * Reads one order with its lines.
     *
     * @param id order primary key
     * @return the order, empty when the id is blank or unknown
     */
    public Optional<PurchaseOrder> find(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return orderDao.find(id.trim());
    }

    private void createCopies(Connection connection, String orderId) throws SQLException {
        List<PurchaseItem> items = orderDao.items(connection, orderId);
        for (PurchaseItem item : items) {
            if (item.getDocumentId() == null || item.getDocumentId().isBlank()) {
                throw new LibraryException("Dòng hàng thiếu tài liệu, không thể nhận hàng");
            }
            requirePhysicalDocument(connection, item.getDocumentId());
            String policy = orderDao.loanPolicyOfDocument(connection, item.getDocumentId())
                    .orElseThrow(() -> new LibraryException(
                            "Không tìm thấy tài liệu " + item.getDocumentId()));
            for (int unit = 0; unit < item.getQuantity(); unit++) {
                String slotId = orderDao.lockSlotWithRoom(connection, policy)
                        .orElseThrow(() -> new LibraryException(
                                "Không còn ô kệ trống thuộc khu chính sách " + policy));
                copyDao.addCopy(connection, item.getDocumentId(), barcodes.get(), slotId);
            }
        }
    }

    private void requirePhysicalDocument(Connection connection, String documentId)
            throws SQLException {
        String docType = orderDao.documentType(connection, documentId)
                .orElseThrow(() -> new LibraryException("Không tìm thấy tài liệu " + documentId));
        DocumentType type = DocumentTypes.of(docType);
        if (!type.allowsPhysicalCopies()) {
            throw new LibraryException("Ebook không có bản sao vật lý");
        }
    }

    private BudgetRow requireBudget(Connection connection, OrderRow order) throws SQLException {
        int fiscalYear = order.orderDate().getYear();
        BudgetRow budget = orderDao.lockBudget(connection, fiscalYear)
                .orElseThrow(() -> new LibraryException(
                        "Chưa có ngân sách cho năm " + fiscalYear));
        BigDecimal committed = orderDao.committedCost(connection, fiscalYear, order.id());
        BigDecimal after = budget.spentAmount().add(committed).add(order.totalCost());
        if (after.compareTo(budget.totalAmount()) > 0) {
            throw new LibraryException("Vượt ngân sách năm " + fiscalYear
                    + " (đã chi " + budget.spentAmount() + ", đã cam kết " + committed + ")");
        }
        return budget;
    }

    private OrderRow lockedOrder(Connection connection, String orderId) throws SQLException {
        return orderDao.lockOrder(connection, orderId)
                .orElseThrow(() -> new LibraryException(MISSING_ORDER));
    }

    private static void requireTransition(PurchaseState current, PurchaseState target) {
        if (!current.canTransitionTo(target)) {
            throw new LibraryException("Không thể chuyển trạng thái đơn mua từ "
                    + current + " sang " + target);
        }
    }

    private static List<Item> validated(List<Item> items) {
        if (items == null || items.isEmpty()) {
            throw new LibraryException("Đơn mua phải có ít nhất một dòng hàng");
        }
        List<Item> lines = new ArrayList<>(items.size());
        for (Item item : items) {
            lines.add(validatedItem(item));
        }
        return lines;
    }

    private static Item validatedItem(Item item) {
        if (item == null) {
            throw new LibraryException("Dòng hàng không hợp lệ");
        }
        String documentId = requiredText(item.documentId(), "Dòng hàng phải chọn tài liệu có sẵn");
        requireQuantity(item.quantity());
        requirePrice(item.unitPrice());
        return new Item(documentId, item.quantity(), item.unitPrice());
    }

    private static void requireQuantity(int quantity) {
        if (quantity <= MIN_QUANTITY) {
            throw new LibraryException("Số lượng phải lớn hơn 0");
        }
        if (quantity > MAX_QUANTITY) {
            throw new LibraryException("Số lượng không được vượt quá " + MAX_QUANTITY);
        }
    }

    private static void requirePrice(BigDecimal unitPrice) {
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= MIN_PRICE) {
            throw new LibraryException("Đơn giá phải lớn hơn 0");
        }
        if (unitPrice.stripTrailingZeros().scale() > MONEY_SCALE) {
            throw new LibraryException("Đơn giá chỉ được có tối đa " + MONEY_SCALE
                    + " chữ số thập phân");
        }
        if (unitPrice.compareTo(MAX_UNIT_PRICE) > 0) {
            throw new LibraryException("Đơn giá không được vượt quá " + MAX_UNIT_PRICE);
        }
    }

    private static BigDecimal totalOf(List<Item> items) {
        BigDecimal total = BigDecimal.ZERO;
        for (Item item : items) {
            total = total.add(item.unitPrice().multiply(BigDecimal.valueOf(item.quantity())));
        }
        BigDecimal rounded = total.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        if (rounded.compareTo(MAX_TOTAL) > 0) {
            throw new LibraryException("Tổng tiền đơn mua vượt quá giới hạn lưu trữ");
        }
        return rounded;
    }

    private static String requiredText(String value, String message) {
        String text = optionalText(value);
        if (text == null) {
            throw new LibraryException(message);
        }
        return text;
    }

    private static String optionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
