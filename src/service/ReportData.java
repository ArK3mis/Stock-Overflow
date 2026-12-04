package src.service;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import src.util.Dates;

/**
 * A finished report: a title, a few summary lines and one table.
 * The same object is shown on screen and written to CSV or PDF, so the
 * numbers can never differ between the screen and the exported file.
 *
 * Cells hold real values (BigDecimal, Integer, text, dates); each output
 * decides how to format them.
 */
public class ReportData {

    public final String title;
    public String subtitle = "";
    public String note;                                        // shown under the summary (e.g. profit coverage)
    public final List<String> columns = new ArrayList<>();
    public final List<Object[]> rows = new ArrayList<>();
    public final List<Object[]> summary = new ArrayList<>();   // {label, value}

    public ReportData(String title, String... columns) {
        this.title = title;
        for (String c : columns) {
            this.columns.add(c);
        }
    }

    public ReportData row(Object... cells) {
        rows.add(cells);
        return this;
    }

    public ReportData summary(String label, Object value) {
        summary.add(new Object[]{label, value});
        return this;
    }

    /** Right-aligned column? (first non-empty cell is a number) */
    public boolean isNumeric(int column) {
        for (Object[] row : rows) {
            if (column < row.length && row[column] != null) {
                return row[column] instanceof Number;
            }
        }
        return false;
    }

    // =====================================================
    // FORMATTING
    // =====================================================

    /** For the screen and PDF: 1,250.00 */
    public static String display(Object value) {

        if (value == null) {
            return "";
        }
        if (value instanceof BigDecimal) {
            return new DecimalFormat("#,##0.00").format(value);
        }
        if (value instanceof Integer || value instanceof Long) {
            return new DecimalFormat("#,##0").format(value);
        }
        if (value instanceof LocalDateTime) {
            return Dates.format((LocalDateTime) value);
        }
        if (value instanceof LocalDate) {
            return Dates.format((LocalDate) value);
        }
        return String.valueOf(value);
    }

    /** For CSV: plain numbers (1250.00), no thousands separators. */
    public static String csv(Object value) {

        if (value == null) {
            return "";
        }
        if (value instanceof BigDecimal) {
            return ((BigDecimal) value).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
        }
        return display(value).replace("\r", " ").replace("\n", " ");
    }
}
