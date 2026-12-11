package quanlythuvien.web.servlet;

import quanlythuvien.dao.PurchaseOrderDao;
import quanlythuvien.model.OptionRef;
import quanlythuvien.model.PurchaseState;
import quanlythuvien.service.LibraryException;

import javax.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Parsing and option helpers shared by {@link PurchaseServlet}, kept apart so
 * the servlet stays inside the class complexity budget.
 */
final class PurchaseWeb {

    private static final String PARAM_DOCUMENT = "documentId";
    private static final String PARAM_QUANTITY = "quantity";
    private static final String PARAM_UNIT_PRICE = "unitPrice";
    private static final int MAX_LINES = 50;

    private PurchaseWeb() {
    }

    /**
     * Reads the draft lines posted by the form, skipping rows without a
     * document.
     *
     * @param request current request
     * @return lines to validate by the service
     * @throws LibraryException when a quantity or price is not a number
     */
    static List<PurchaseOrderDao.Item> readItems(HttpServletRequest request) {
        String[] documents = request.getParameterValues(PARAM_DOCUMENT);
        String[] quantities = request.getParameterValues(PARAM_QUANTITY);
        String[] prices = request.getParameterValues(PARAM_UNIT_PRICE);
        if (documents == null) {
            return List.of();
        }
        if (documents.length > MAX_LINES) {
            throw new LibraryException("Đơn mua chỉ được tối đa " + MAX_LINES + " dòng hàng");
        }
        List<PurchaseOrderDao.Item> items = new ArrayList<>();
        for (int index = 0; index < documents.length; index++) {
            String documentId = LoanWeb.text(documents[index]);
            if (documentId == null) {
                continue;
            }
            items.add(new PurchaseOrderDao.Item(documentId,
                    parseQuantity(valueAt(quantities, index)),
                    parsePrice(valueAt(prices, index))));
        }
        return items;
    }

    /**
     * Parses the optional status filter.
     *
     * @param raw raw parameter
     * @return state, or {@code null} for every state
     */
    static PurchaseState parseStatus(String raw) {
        String value = LoanWeb.text(raw);
        if (value == null) {
            return null;
        }
        try {
            return PurchaseState.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Status options for the filter select.
     *
     * @return all states with Vietnamese labels
     */
    static List<OptionRef> stateOptions() {
        List<OptionRef> options = new ArrayList<>();
        for (PurchaseState state : PurchaseState.values()) {
            options.add(new OptionRef(state.name(), state.label()));
        }
        return options;
    }

    /**
     * Flash message describing a successful action.
     *
     * @param action  action name
     * @param orderId order primary key
     * @return message shown on the next page
     */
    static String flashFor(String action, String orderId) {
        return switch (action) {
            case "submit" -> "Đã gửi duyệt đơn mua " + orderId;
            case "receive" -> "Đã nhận hàng cho đơn mua " + orderId;
            case "cancel" -> "Đã huỷ đơn mua " + orderId;
            case "approve" -> "Đã duyệt đơn mua " + orderId;
            default -> "Thao tác không hợp lệ";
        };
    }

    private static int parseQuantity(String raw) {
        String text = LoanWeb.text(raw);
        if (text == null) {
            throw new LibraryException("Số lượng không được để trống");
        }
        try {
            int quantity = Integer.parseInt(text);
            if (quantity <= 0) {
                throw new LibraryException("Số lượng phải lớn hơn 0");
            }
            return quantity;
        } catch (NumberFormatException e) {
            throw new LibraryException("Số lượng không hợp lệ: " + text, e);
        }
    }

    private static BigDecimal parsePrice(String raw) {
        String text = LoanWeb.text(raw);
        if (text == null) {
            throw new LibraryException("Đơn giá không được để trống");
        }
        try {
            BigDecimal price = new BigDecimal(text);
            if (price.compareTo(BigDecimal.ZERO) <= 0) {
                throw new LibraryException("Đơn giá phải lớn hơn 0");
            }
            return price;
        } catch (NumberFormatException e) {
            throw new LibraryException("Đơn giá không hợp lệ: " + text, e);
        }
    }

    private static String valueAt(String[] values, int index) {
        return values != null && index < values.length ? values[index] : null;
    }
}
