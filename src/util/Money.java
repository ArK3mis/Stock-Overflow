package src.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;

/** Money helpers. All amounts are BigDecimal with 2 decimals (never double arithmetic). */
public final class Money {

    public static final BigDecimal ZERO = new BigDecimal("0.00");
    public static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999.99");

    private Money() {
    }

    public static BigDecimal round(BigDecimal value) {
        return value == null ? ZERO : value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal of(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    /** Peso format for the screen, e.g. ₱1,250.00 */
    public static String format(BigDecimal value) {
        NumberFormat f = NumberFormat.getCurrencyInstance(new Locale("en", "PH"));
        return f.format(round(value));
    }

    public static String format(double value) {
        return format(of(value));
    }

    /** Plain number for CSV files, e.g. 1250.00 */
    public static String plain(BigDecimal value) {
        return round(value).toPlainString();
    }

    /** "PHP 1,250.00" - used in PDFs and receipts (standard PDF fonts have no peso sign). */
    public static String php(BigDecimal value) {
        NumberFormat f = NumberFormat.getNumberInstance(Locale.US);
        f.setMinimumFractionDigits(2);
        f.setMaximumFractionDigits(2);
        return "PHP " + f.format(round(value));
    }

    /**
     * Parses text typed by the user. Returns null when it is not a valid
     * non-negative amount (so the screen can show a clear message).
     */
    public static BigDecimal parse(String text) {
        if (text == null) {
            return null;
        }
        String cleaned = text.trim().replace(",", "").replace("₱", "");
        if (cleaned.isEmpty() || cleaned.length() > 14) {
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(cleaned);
            if (value.signum() < 0 || value.scale() > 2 || value.compareTo(MAX_AMOUNT) > 0) {
                return null;
            }
            return round(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
