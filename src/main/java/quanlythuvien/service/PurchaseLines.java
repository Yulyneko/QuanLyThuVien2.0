package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import quanlythuvien.dao.PurchaseOrderDao.Item;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Validation and total calculation for the lines of a purchase order draft.
 */
final class PurchaseLines {

    private static final int MONEY_SCALE = 2;
    private static final int MIN_QUANTITY = 0;
    private static final int MAX_QUANTITY = 9999;
    private static final int MIN_PRICE = 0;
    private static final BigDecimal MAX_UNIT_PRICE = new BigDecimal("99999999.99");
    private static final BigDecimal MAX_TOTAL = new BigDecimal("9999999999.99");

    private PurchaseLines() {
    }

    static List<Item> validated(List<Item> items) {
        if (items == null || items.isEmpty()) {
            throw new LibraryException("Đơn mua phải có ít nhất một dòng hàng");
        }
        List<Item> lines = new ArrayList<>(items.size());
        for (Item item : items) {
            lines.add(validatedItem(item));
        }
        return lines;
    }

    static BigDecimal totalOf(List<Item> items) {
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
