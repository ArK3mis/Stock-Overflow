package src.service;

import src.security.Permission;
import src.security.Session;
import src.util.PdfWriter;

import java.io.File;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** Writes a finished report to a CSV or PDF file. */
public class ExportService {

    // =====================================================
    // CSV
    // =====================================================

    public void exportCsv(ReportData data, File file) {

        Session.require(Permission.REPORT_EXPORT);

        try (Writer w = new OutputStreamWriter(Files.newOutputStream(file.toPath()), StandardCharsets.UTF_8)) {

            w.write('﻿');   // lets Excel open it as UTF-8

            w.write(quote(data.title) + "\r\n");
            w.write(quote(data.subtitle) + "\r\n");

            for (Object[] s : data.summary) {
                w.write(quote(String.valueOf(s[0])) + "," + quote(ReportData.csv(s[1])) + "\r\n");
            }

            w.write("\r\n");

            List<String> header = new ArrayList<>();
            for (String c : data.columns) {
                header.add(quote(c));
            }
            w.write(String.join(",", header) + "\r\n");

            for (Object[] row : data.rows) {
                List<String> cells = new ArrayList<>();
                for (Object cell : row) {
                    cells.add(quote(ReportData.csv(cell)));
                }
                w.write(String.join(",", cells) + "\r\n");
            }

            if (data.note != null) {
                w.write("\r\n" + quote(data.note) + "\r\n");
            }

        } catch (IOException e) {
            System.err.println("CSV export failed: " + e.getMessage());
            throw new BusinessException("The file could not be saved. Check the folder and try again.");
        }

        ActivityLogger.log("REPORT_EXPORT", "Exported \"" + data.title + "\" as CSV (" + data.rows.size() + " rows)");
    }

    /** Quotes a cell. Text that starts with = + - @ is defused so spreadsheets never run it as a formula. */
    static String quote(String value) {

        String v = value == null ? "" : value;

        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0 && !isPlainNumber(v)) {
            v = "'" + v;
        }

        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    private static boolean isPlainNumber(String v) {
        return v.matches("-?\\d+(\\.\\d+)?");
    }

    // =====================================================
    // PDF
    // =====================================================

    public void exportPdf(ReportData data, File file) {

        Session.require(Permission.REPORT_EXPORT);

        try {
            buildPdf(data).save(file);
        } catch (IOException e) {
            System.err.println("PDF export failed: " + e.getMessage());
            throw new BusinessException("The file could not be saved. Check the folder and try again.");
        }

        ActivityLogger.log("REPORT_EXPORT", "Exported \"" + data.title + "\" as PDF (" + data.rows.size() + " rows)");
    }

    private static String fit(String s, int width, boolean right) {

        if (s.length() > width) {
            s = s.substring(0, Math.max(0, width - 3)) + "...";
        }

        StringBuilder pad = new StringBuilder();
        for (int i = s.length(); i < width; i++) {
            pad.append(' ');
        }

        return right ? pad + s : s + pad;
    }

    static PdfWriter buildPdf(ReportData data) {

        int cols = data.columns.size();

        // Column widths (in characters) from the widest value, capped so one long note cannot take the page
        int[] w = new int[cols];
        boolean[] right = new boolean[cols];

        for (int c = 0; c < cols; c++) {
            w[c] = data.columns.get(c).length();
            right[c] = data.isNumeric(c);
            for (Object[] row : data.rows) {
                if (c < row.length) {
                    w[c] = Math.max(w[c], ReportData.display(row[c]).length());
                }
            }
            w[c] = Math.min(w[c], 34);
        }

        int total = 2 * (cols - 1);
        for (int x : w) {
            total += x;
        }

        boolean landscape = total > 80;
        float pw = landscape ? 842f : 595f;
        float ph = landscape ? 595f : 842f;
        float margin = 36f;

        // Courier is 0.6 em wide: choose the largest size (max 9pt) that fits the page width
        float size = Math.min(9f, (pw - 2 * margin) / (total * 0.6f));
        size = Math.max(size, 5f);
        float lineH = size * 1.55f;

        PdfWriter pdf = new PdfWriter(pw, ph);

        float y = margin + 14;
        pdf.text(PdfWriter.HELVETICA_BOLD, 16, margin, y, data.title);
        y += 16;
        pdf.text(PdfWriter.HELVETICA, 9, margin, y, data.subtitle, 0.35f);
        y += 18;

        for (Object[] s : data.summary) {
            pdf.text(PdfWriter.HELVETICA, 10, margin, y, String.valueOf(s[0]) + ":", 0.25f);
            pdf.text(PdfWriter.HELVETICA_BOLD, 10, margin + 230, y, ReportData.display(s[1]));
            y += 14;
        }

        if (data.note != null) {
            y += 2;
            for (String part : wrap(data.note, 120)) {
                pdf.text(PdfWriter.HELVETICA, 8.5f, margin, y, part, 0.35f);
                y += 11;
            }
        }

        y += 10;

        float bottom = ph - margin - 14;
        boolean header = true;

        for (int pass = -1; pass < data.rows.size(); pass++) {

            if (y + lineH > bottom) {
                pdf.newPage();
                y = margin + 10;
                header = true;
            }

            if (header || pass == -1) {

                StringBuilder line = new StringBuilder();
                for (int c = 0; c < cols; c++) {
                    line.append(fit(data.columns.get(c), w[c], right[c]));
                    if (c < cols - 1) line.append("  ");
                }

                pdf.fillRect(margin - 3, y - size - 1, pw - 2 * margin + 6, lineH + 1, 0.9f);
                pdf.text(PdfWriter.COURIER_BOLD, size, margin, y, line.toString());
                y += lineH;
                header = false;

                if (pass == -1) {
                    continue;
                }
            }

            Object[] row = data.rows.get(pass);
            StringBuilder line = new StringBuilder();

            for (int c = 0; c < cols; c++) {
                String cell = c < row.length ? ReportData.display(row[c]) : "";
                line.append(fit(cell, w[c], right[c]));
                if (c < cols - 1) line.append("  ");
            }

            boolean totalRow = row.length > 0 && "TOTAL".equals(row[0]);

            if (totalRow) {
                pdf.line(margin - 3, y - size - 1, pw - margin + 3, y - size - 1, 0.6f, 0.3f);
            }

            pdf.text(totalRow ? PdfWriter.COURIER_BOLD : PdfWriter.COURIER, size, margin, y, line.toString());
            y += lineH;
        }

        if (data.rows.isEmpty()) {
            pdf.text(PdfWriter.HELVETICA, 10, margin, y + 6, "No records for this report.", 0.4f);
        }

        // Footer with page numbers
        for (int p = 0; p < pdf.pageCount(); p++) {
            pdf.textOnPage(p, PdfWriter.HELVETICA, 8, pw - margin - 70, ph - margin + 4,
                    "Page " + (p + 1) + " of " + pdf.pageCount(), 0.4f);
            pdf.textOnPage(p, PdfWriter.HELVETICA, 8, margin, ph - margin + 4, "Stock Overflow", 0.4f);
        }

        return pdf;
    }

    private static List<String> wrap(String text, int width) {

        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();

        for (String word : text.split(" ")) {
            if (line.length() + word.length() + 1 > width && line.length() > 0) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) line.append(' ');
            line.append(word);
        }

        if (line.length() > 0) {
            lines.add(line.toString());
        }

        return lines;
    }
}
