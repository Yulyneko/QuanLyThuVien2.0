package quanlythuvien.util;

import java.util.Locale;
import java.util.UUID;

/**
 * Generates barcodes for document copies created by receiving a purchase
 * order. The value is unique per copy and short enough for the
 * {@code document_copy.barcode} column.
 */
public final class Barcodes {

    private static final String PREFIX = "BC";
    private static final int SUFFIX_LENGTH = 10;

    private Barcodes() {
    }

    /**
     * @return a new barcode such as {@code BC1A2B3C4D5E}
     */
    public static String next() {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        return PREFIX + suffix.substring(0, SUFFIX_LENGTH).toUpperCase(Locale.ROOT);
    }
}
