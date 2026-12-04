package src.service;

import src.model.Sale;
import src.model.SaleItem;
import src.model.SaleReturn;
import src.security.Permission;
import src.security.Session;
import src.service.SettingsService.StoreInfo;
import src.util.Dates;
import src.util.Money;
import src.util.PdfWriter;

import java.awt.*;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

/** Builds a receipt as plain monospaced lines, then previews, prints or saves it as PDF. */
public class ReceiptService {

    public static final int WIDTH = 42;

    private static String money(BigDecimal v) {
        return new DecimalFormat("#,##0.00").format(Money.round(v));
    }

    private static String center(String s) {
        if (s.length() >= WIDTH) return s.substring(0, WIDTH);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < (WIDTH - s.length()) / 2; i++) sb.append(' ');
        return sb + s;
    }

    private static String leftRight(String left, String right) {
        int space = WIDTH - right.length();
        if (left.length() > space - 1) left = left.substring(0, Math.max(0, space - 2)) + ".";
        StringBuilder sb = new StringBuilder(left);
        while (sb.length() < space) sb.append(' ');
        return sb + right;
    }

    private static String rule(char c) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < WIDTH; i++) sb.append(c);
        return sb.toString();
    }

    private static List<String> wrap(String text, int width) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (line.length() + word.length() + 1 > width && line.length() > 0) {
                out.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) line.append(' ');
            line.append(word);
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    /** The receipt text. Prices are the ones saved with the sale, so reprints always match the original. */
    public List<String> lines(Sale sale, StoreInfo store, List<SaleReturn> returns) {

        List<String> l = new ArrayList<>();

        for (String part : wrap(store.name.toUpperCase(), WIDTH)) l.add(center(part));
        for (String part : wrap(store.address, WIDTH)) l.add(center(part));

        l.add(rule('='));
        l.add("Receipt : " + sale.getReceiptNo());
        l.add("Date    : " + Dates.format(sale.getSaleDate()));
        l.add("Cashier : " + sale.getCashierName());
        l.add(rule('-'));

        for (SaleItem i : sale.getItems()) {
            for (String part : wrap(i.getProductName(), WIDTH)) l.add(part);
            l.add(leftRight("  " + i.getQuantity() + " x " + money(i.getUnitPrice()), money(i.getLineSubtotal())));
        }

        l.add(rule('-'));
        l.add(leftRight("Subtotal", money(sale.getSubtotal())));

        if (sale.getDiscountAmount().signum() > 0) {
            String label = "PERCENT".equals(sale.getDiscountType())
                    ? "Discount (" + sale.getDiscountValue().stripTrailingZeros().toPlainString() + "%)"
                    : "Discount";
            l.add(leftRight(label, "-" + money(sale.getDiscountAmount())));
        }

        l.add(leftRight("TOTAL (PHP)", money(sale.getTotal())));
        l.add(rule('-'));
        l.add(leftRight("Payment", SaleService.PaymentMethod.fromDb(sale.getPaymentMethod()).label));

        if (sale.getPaymentReference() != null) {
            l.add(leftRight("Reference", sale.getPaymentReference()));
        }

        l.add(leftRight("Amount received", money(sale.getAmountTendered())));
        l.add(leftRight("Change", money(sale.getChangeAmount())));

        if (returns != null && !returns.isEmpty()) {
            l.add(rule('-'));
            l.add(center("RETURNS / REFUNDS"));
            for (SaleReturn r : returns) {
                l.add(leftRight(r.getReturnNo() + " " + Dates.format(r.getReturnDate().toLocalDate()),
                        "-" + money(r.getRefundTotal())));
            }
            l.add(leftRight("NET AFTER REFUNDS", money(sale.getNetTotal())));
        }

        l.add(rule('='));

        for (String part : wrap(store.footer, WIDTH)) l.add(center(part));

        return l;
    }

    // =====================================================
    // PDF
    // =====================================================

    public void savePdf(List<String> lines, File file) {

        Session.require(Permission.RECEIPT_VIEW);

        float size = 8f;
        float lineH = 10.5f;
        float margin = 12f;
        float width = WIDTH * 0.6f * size + 2 * margin;
        float height = margin * 2 + lines.size() * lineH + 6;

        PdfWriter pdf = new PdfWriter(width, height);

        float y = margin + size;
        for (String line : lines) {
            pdf.text(PdfWriter.COURIER, size, margin, y, line);
            y += lineH;
        }

        try {
            pdf.save(file);
        } catch (IOException e) {
            System.err.println("Receipt PDF failed: " + e.getMessage());
            throw new BusinessException("The file could not be saved. Check the folder and try again.");
        }
    }

    // =====================================================
    // PRINT
    // =====================================================

    /** Opens the system print dialog. Returns false when the user cancels. */
    public boolean print(List<String> lines, String jobName) {

        Session.require(Permission.RECEIPT_VIEW);

        PrinterJob job = PrinterJob.getPrinterJob();
        job.setJobName(jobName);

        Printable printable = (graphics, pageFormat, pageIndex) -> {

            Font font = new Font(Font.MONOSPACED, Font.PLAIN, 8);
            Graphics2D g2 = (Graphics2D) graphics;
            g2.setFont(font);
            g2.setColor(Color.BLACK);

            int lineHeight = g2.getFontMetrics().getHeight();
            int perPage = Math.max(1, (int) (pageFormat.getImageableHeight() / lineHeight));
            int first = pageIndex * perPage;

            if (first >= lines.size()) {
                return Printable.NO_SUCH_PAGE;
            }

            double y = pageFormat.getImageableY() + g2.getFontMetrics().getAscent();

            for (int i = first; i < Math.min(lines.size(), first + perPage); i++) {
                g2.drawString(lines.get(i), (float) pageFormat.getImageableX() + 4, (float) y);
                y += lineHeight;
            }

            return Printable.PAGE_EXISTS;
        };

        job.setPrintable(printable);

        if (!job.printDialog()) {
            return false;
        }

        try {
            job.print();
            return true;
        } catch (PrinterException e) {
            System.err.println("Print failed: " + e.getMessage());
            throw new BusinessException("The receipt could not be printed. Check the printer and try again.");
        }
    }
}
