package quanlythuvien.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Formats Vietnamese dong amounts for display. Dong has no subunit, so the
 * value is rounded to a whole number and digit groups are separated by a
 * single (non-breaking) space, for example {@code 1 200 000}.
 */
public final class Money {

    /** Non-breaking space, keeps a grouped amount on one line. */
    private static final char GROUP_SEPARATOR = '\u00A0';
    private static final int GROUP_SIZE = 3;

    private Money() {
    }

    /**
     * @param value amount in dong, may be {@code null}
     * @return grouped digits without decimals or currency symbol
     */
    public static String format(BigDecimal value) {
        if (value == null) {
            return "0";
        }
        BigDecimal rounded = value.setScale(0, RoundingMode.HALF_UP);
        String digits = rounded.abs().toBigInteger().toString();
        StringBuilder out = new StringBuilder(digits.length() + (digits.length() / GROUP_SIZE) + 1);
        if (rounded.signum() < 0) {
            out.append('-');
        }
        int head = digits.length() % GROUP_SIZE;
        if (head == 0) {
            head = GROUP_SIZE;
        }
        out.append(digits, 0, head);
        for (int i = head; i < digits.length(); i += GROUP_SIZE) {
            out.append(GROUP_SEPARATOR).append(digits, i, i + GROUP_SIZE);
        }
        return out.toString();
    }
}
