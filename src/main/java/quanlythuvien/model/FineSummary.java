package quanlythuvien.model;

import java.math.BigDecimal;
import java.time.LocalDate;

import quanlythuvien.util.Money;

/**
 * One fine row joined with its loan and reader, used by the fine screens.
 *
 * @param fineId       fine primary key
 * @param loanId       loan that produced the fine
 * @param readerId     reader who owes the fine
 * @param readerName   reader full name
 * @param cardNumber   reader card code
 * @param fineType     fine category
 * @param damageLevel  damage severity, only for {@link FineType#DAMAGE}
 * @param basePrice    document price at assessment time
 * @param daysLate     number of late days
 * @param amount       fine amount in whole dong
 * @param paid         true once collected
 * @param paymentDate  collection date, may be {@code null}
 * @param waivedReason reason recorded when the fine was waived
 * @param waivedBy     admin who waived the fine, may be {@code null}
 */
public record FineSummary(
        String fineId,
        String loanId,
        String readerId,
        String readerName,
        String cardNumber,
        FineType fineType,
        DamageLevel damageLevel,
        BigDecimal basePrice,
        int daysLate,
        BigDecimal amount,
        boolean paid,
        LocalDate paymentDate,
        String waivedReason,
        String waivedBy) {

    // Bean-style getters for JSP EL 3.0.

    /** @return fine primary key */
    public String getFineId() {
        return fineId;
    }

    /** @return loan that produced the fine */
    public String getLoanId() {
        return loanId;
    }

    /** @return reader who owes the fine */
    public String getReaderId() {
        return readerId;
    }

    /** @return reader full name */
    public String getReaderName() {
        return readerName;
    }

    /** @return reader card code */
    public String getCardNumber() {
        return cardNumber;
    }

    /** @return fine category */
    public FineType getFineType() {
        return fineType;
    }

    /** @return Vietnamese category label */
    public String getTypeLabel() {
        return fineType == null ? "" : fineType.label();
    }

    /** @return damage severity, may be {@code null} */
    public DamageLevel getDamageLevel() {
        return damageLevel;
    }

    /** @return Vietnamese damage label, empty when not a damage fine */
    public String getDamageLabel() {
        return damageLevel == null ? "" : damageLevel.label();
    }

    /** @return document price at assessment time */
    public BigDecimal getBasePrice() {
        return basePrice;
    }

    /** @return number of late days */
    public int getDaysLate() {
        return daysLate;
    }

    /** @return fine amount in whole dong */
    public BigDecimal getAmount() {
        return amount;
    }

    /** @return true once collected */
    public boolean isPaid() {
        return paid;
    }

    /** @return collection date, may be {@code null} */
    public LocalDate getPaymentDate() {
        return paymentDate;
    }

    /** @return reason recorded when the fine was waived, may be {@code null} */
    public String getWaivedReason() {
        return waivedReason;
    }

    /** @return admin who waived the fine, may be {@code null} */
    public String getWaivedBy() {
        return waivedBy;
    }

    /** @return true when an admin waived the fine */
    public boolean isWaived() {
        return waivedBy != null;
    }

    /** @return true when the fine is neither collected nor waived */
    public boolean isUnpaid() {
        return !paid && !isWaived();
    }

    /** @return amount formatted as grouped dong, e.g. {@code 50 000} */
    public String getAmountLabel() {
        return Money.format(amount);
    }

    /** @return Vietnamese status label */
    public String getStatusLabel() {
        if (paid) {
            return "Đã thu";
        }
        return isWaived() ? "Đã miễn" : "Chưa thu";
    }
}
