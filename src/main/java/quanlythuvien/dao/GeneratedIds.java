package quanlythuvien.dao;

import java.util.Locale;
import java.util.UUID;

/**
 * Generates short primary keys for tables whose ids are {@code VARCHAR(20)} and
 * have no auto-increment (MariaDB schema).
 */
final class GeneratedIds {

    private static final int SUFFIX_LENGTH = 8;
    private static final String DOCUMENT_PREFIX = "DOC";
    private static final String COPY_PREFIX = "CPY";
    private static final String PERSON_PREFIX = "PSN";
    private static final String LOAN_PREFIX = "L";
    private static final String RESERVATION_PREFIX = "R";
    private static final String FINE_PREFIX = "F";
    private static final String PURCHASE_ORDER_PREFIX = "PO";
    private static final String PURCHASE_ITEM_PREFIX = "POI";
    private static final String SUPPLIER_PREFIX = "SUP";
    private static final String BUDGET_PREFIX = "B";
    private static final String AUTHOR_PREFIX = "AU";

    private GeneratedIds() {
    }

    /**
     * @return a new document id such as {@code DOC1A2B3C4D}
     */
    static String documentId() {
        return DOCUMENT_PREFIX + randomSuffix();
    }

    /**
     * @return a new copy id such as {@code CPY1A2B3C4D}
     */
    static String copyId() {
        return COPY_PREFIX + randomSuffix();
    }

    /**
     * @return a new person id such as {@code PSN1A2B3C4D}
     */
    static String personId() {
        return PERSON_PREFIX + randomSuffix();
    }

    /**
     * @return a new loan id such as {@code L1A2B3C4D}
     */
    static String loanId() {
        return LOAN_PREFIX + randomSuffix();
    }

    /**
     * @return a new reservation id such as {@code R1A2B3C4D}
     */
    static String reservationId() {
        return RESERVATION_PREFIX + randomSuffix();
    }

    /**
     * @return a new fine id such as {@code F1A2B3C4D}
     */
    static String fineId() {
        return FINE_PREFIX + randomSuffix();
    }

    /**
     * @return a new purchase order id such as {@code PO1A2B3C4D}
     */
    static String purchaseOrderId() {
        return PURCHASE_ORDER_PREFIX + randomSuffix();
    }

    /**
     * @return a new purchase order item id such as {@code POI1A2B3C4D}
     */
    static String purchaseItemId() {
        return PURCHASE_ITEM_PREFIX + randomSuffix();
    }

    /**
     * @return a new supplier id such as {@code SUP1A2B3C4D}
     */
    static String supplierId() {
        return SUPPLIER_PREFIX + randomSuffix();
    }

    /**
     * @return a new budget id such as {@code B1A2B3C4D}
     */
    static String budgetId() {
        return BUDGET_PREFIX + randomSuffix();
    }

    /**
     * @return a new author id such as {@code AU1A2B3C4D}
     */
    static String authorId() {
        return AUTHOR_PREFIX + randomSuffix();
    }

    private static String randomSuffix() {
        String hex = UUID.randomUUID().toString().replace("-", "");
        return hex.substring(0, SUFFIX_LENGTH).toUpperCase(Locale.ROOT);
    }
}
