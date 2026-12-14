package quanlythuvien.model;

import java.math.BigDecimal;

import quanlythuvien.util.Money;

/**
 * One line of a purchase order: a document, its quantity and unit price.
 */
public record PurchaseItem(String id, String documentId, String documentTitle,
                           int quantity, BigDecimal unitPrice) {

    // Bean-style getters for JSP EL 3.0, which resolves properties through getX().

    /** @return item primary key */
    public String getId() {
        return id;
    }

    /** @return purchased document, never {@code null} on a received order */
    public String getDocumentId() {
        return documentId;
    }

    /** @return document title captured when the draft was created */
    public String getDocumentTitle() {
        return documentTitle;
    }

    /** @return number of copies ordered */
    public int getQuantity() {
        return quantity;
    }

    /** @return price of one copy in whole dong */
    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    /** @return {@code quantity * unitPrice} */
    public BigDecimal getLineTotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    /** @return unit price formatted as grouped dong */
    public String getUnitPriceLabel() {
        return Money.format(unitPrice);
    }

    /** @return line total formatted as grouped dong */
    public String getLineTotalLabel() {
        return Money.format(getLineTotal());
    }
}
