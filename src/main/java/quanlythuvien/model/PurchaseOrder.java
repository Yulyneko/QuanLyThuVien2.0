package quanlythuvien.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import quanlythuvien.util.Money;

/**
 * Purchase order shown on the list and detail screens.
 *
 * @param id            order primary key
 * @param supplierId    supplier primary key
 * @param supplierName  supplier display name
 * @param orderDate     date taken from the service clock when the draft was made
 * @param status        lifecycle state
 * @param totalCost     sum of every line total
 * @param createdBy     librarian who drafted the order, may be {@code null}
 * @param approvedBy    admin who approved the order, may be {@code null}
 * @param approvedAt    approval timestamp, may be {@code null}
 * @param receivedAt    receiving timestamp, may be {@code null}
 * @param cancelReason  reason recorded when cancelled, may be {@code null}
 * @param items         order lines, empty on the list screen
 */
public record PurchaseOrder(String id, String supplierId, String supplierName,
                            LocalDate orderDate, PurchaseState status, BigDecimal totalCost,
                            String createdBy, String approvedBy, LocalDateTime approvedAt,
                            LocalDateTime receivedAt, String cancelReason, List<PurchaseItem> items) {

    /**
     * Copies the lines so callers cannot mutate the order afterwards.
     *
     * @param items order lines
     */
    public PurchaseOrder {
        items = List.copyOf(items);
    }

    // Bean-style getters for JSP EL 3.0, which resolves properties through getX().

    /** @return order primary key */
    public String getId() {
        return id;
    }

    /** @return supplier primary key */
    public String getSupplierId() {
        return supplierId;
    }

    /** @return supplier display name */
    public String getSupplierName() {
        return supplierName;
    }

    /** @return order date */
    public LocalDate getOrderDate() {
        return orderDate;
    }

    /** @return lifecycle state */
    public PurchaseState getStatus() {
        return status;
    }

    /** @return {@link #status} name, convenient for EL comparisons */
    public String getStatusName() {
        return status.name();
    }

    /** @return Vietnamese status label */
    public String getStatusLabel() {
        return status.label();
    }

    /** @return sum of every line total */
    public BigDecimal getTotalCost() {
        return totalCost;
    }

    /** @return librarian who drafted the order */
    public String getCreatedBy() {
        return createdBy;
    }

    /** @return admin who approved the order */
    public String getApprovedBy() {
        return approvedBy;
    }

    /** @return approval timestamp */
    public LocalDateTime getApprovedAt() {
        return approvedAt;
    }

    /** @return receiving timestamp */
    public LocalDateTime getReceivedAt() {
        return receivedAt;
    }

    /** @return cancellation reason */
    public String getCancelReason() {
        return cancelReason;
    }

    /** @return order lines */
    public List<PurchaseItem> getItems() {
        return items;
    }

    /** @return total cost formatted as grouped dong */
    public String getTotalCostLabel() {
        return Money.format(totalCost);
    }

    /** @return number of lines on the order */
    public int getItemCount() {
        return items.size();
    }
}
