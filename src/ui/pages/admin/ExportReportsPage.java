package src.ui.pages.admin;

import src.ui.pages.Page;

import src.service.ExportService;
import src.service.ReportData;
import src.service.ReportService;
import src.service.ReportService.Type;
import src.ui.Dialogs;
import src.ui.Theme;
import src.ui.Ui;
import src.util.Dates;

import java.awt.*;
import java.io.File;
import java.time.LocalDate;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Export any report (sales, stock, returns, logs) to a CSV or PDF file. */
public class ExportReportsPage extends Page {

    private enum Format {
        CSV("CSV (spreadsheet)", "csv"), PDF("PDF (print)", "pdf");

        final String label, extension;

        Format(String label, String extension) {
            this.label = label;
            this.extension = extension;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final ReportService reports = new ReportService();
    private final ExportService exporter = new ExportService();

    private final DateRangeBar range = new DateRangeBar();
    private final JLabel lblResult = Ui.label(" ", Font.PLAIN, 12, Theme.muted());
    private final JLabel lblChosen = Ui.label(" ", Font.BOLD, 15, Theme.text());
    private final JLabel lblChosenNote = Ui.label(" ", Font.PLAIN, 12, Theme.muted());
    private final JLabel lblNoPeriod = Ui.label("This report always shows the current situation, so no dates are needed.",
            Font.PLAIN, 12, Theme.muted());
    private final java.util.Map<Type, Tile> tiles = new java.util.LinkedHashMap<>();

    private Type type = Type.SALES_DAILY;
    private Format format = Format.CSV;

    public ExportReportsPage(Nav nav) {

        super(nav, "Export Reports", "Save a report as a file you can open, share or print.");

        // ---- left: choose a report ----
        JPanel choose = Ui.column();
        choose.add(Ui.label("Choose a report", Font.BOLD, 16, Theme.text()));
        choose.add(Box.createVerticalStrut(2));
        choose.add(Ui.label("Click the report you want to save.", Font.PLAIN, 12, Theme.muted()));
        choose.add(Box.createVerticalStrut(16));

        addGroup(choose, "SALES", Type.SALES_DAILY, Type.SALES_WEEKLY, Type.SALES_MONTHLY,
                Type.SALES_TRANSACTIONS, Type.PRODUCT_SALES, Type.RETURNS);
        addGroup(choose, "INVENTORY", Type.STOCK_LEVELS, Type.LOW_STOCK, Type.INVENTORY_MOVEMENTS);
        addGroup(choose, "SYSTEM", Type.ACTIVITY);

        Ui.Card left = card(new BorderLayout(), 20);
        left.add(choose, BorderLayout.NORTH);

        // ---- right: export settings ----
        Ui.Segmented<Format> formatToggle = new Ui.Segmented<>(Format.values(), Format.CSV, 160, f -> format = f);

        JButton export = Ui.button("Export report", Ui.ButtonKind.PRIMARY);
        export.setPreferredSize(new Dimension(0, 44));
        export.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        export.setAlignmentX(Component.LEFT_ALIGNMENT);
        export.addActionListener(e -> export());

        range.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblNoPeriod.setAlignmentX(Component.LEFT_ALIGNMENT);
        formatToggle.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel summary = Ui.column();
        summary.setBorder(new EmptyBorder(12, 14, 12, 14));
        summary.add(Ui.caption("SELECTED REPORT", Theme.muted()));
        summary.add(Box.createVerticalStrut(4));
        summary.add(lblChosen);
        summary.add(Box.createVerticalStrut(2));
        summary.add(lblChosenNote);

        Ui.Card selectedBox = new Ui.Card(new BorderLayout(), 14, true);
        selectedBox.add(summary, BorderLayout.CENTER);
        selectedBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        selectedBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));

        JPanel settings = Ui.column();
        settings.add(Ui.label("Export settings", Font.BOLD, 16, Theme.text()));
        settings.add(Box.createVerticalStrut(14));
        settings.add(selectedBox);
        settings.add(Box.createVerticalStrut(18));
        settings.add(Ui.caption("PERIOD", Theme.muted()));
        settings.add(Box.createVerticalStrut(6));
        settings.add(range);
        settings.add(lblNoPeriod);
        settings.add(Box.createVerticalStrut(18));
        settings.add(Ui.caption("FILE FORMAT", Theme.muted()));
        settings.add(Box.createVerticalStrut(6));
        settings.add(formatToggle);
        settings.add(Box.createVerticalStrut(24));
        settings.add(export);
        settings.add(Box.createVerticalStrut(12));
        settings.add(lblResult);

        Ui.Card right = card(new BorderLayout(), 20);
        right.add(settings, BorderLayout.NORTH);
        right.setPreferredSize(new Dimension(490, 10));

        JPanel body = Ui.panel(new BorderLayout(16, 0));
        body.add(Ui.scrollBody(wrap(left)), BorderLayout.CENTER);
        body.add(right, BorderLayout.EAST);

        setBody(body);
        select(Type.SALES_DAILY);
    }

    /** Keeps the card at the top of its scroll area instead of stretching it. */
    private static JComponent wrap(JComponent c) {
        Ui.ScrollPanel holder = new Ui.ScrollPanel(new BorderLayout());
        holder.add(c, BorderLayout.NORTH);
        return holder;
    }

    private void addGroup(JPanel parent, String title, Type... types) {

        parent.add(Ui.caption(title, Theme.muted()));
        parent.add(Box.createVerticalStrut(8));

        JPanel grid = Ui.panel(new GridLayout(0, 2, 10, 10));
        grid.setAlignmentX(Component.LEFT_ALIGNMENT);

        for (Type t : types) {
            Tile tile = new Tile(t);
            tiles.put(t, tile);
            grid.add(tile);
        }

        // one column when the window is narrow, so the names are never cut off
        grid.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                int cols = grid.getWidth() < 520 ? 1 : 2;
                GridLayout gl = (GridLayout) grid.getLayout();
                if (gl.getColumns() != cols) {
                    gl.setColumns(cols);
                    grid.revalidate();
                }
            }
        });

        parent.add(grid);
        parent.add(Box.createVerticalStrut(18));
    }

    private void select(Type t) {

        type = t;

        for (Tile tile : tiles.values()) {
            tile.repaint();
        }

        lblChosen.setText(t.label);
        lblChosenNote.setText(describe(t));
        range.setVisible(t.usesDates);
        lblNoPeriod.setVisible(!t.usesDates);
        lblResult.setText(" ");
    }

    private static String describe(Type t) {
        switch (t) {
            case SALES_DAILY:
                return "Revenue, discounts and refunds for each day.";
            case SALES_WEEKLY:
                return "The same totals, grouped by week.";
            case SALES_MONTHLY:
                return "The same totals, grouped by month.";
            case SALES_TRANSACTIONS:
                return "Every sale with its receipt number and payment.";
            case PRODUCT_SALES:
                return "Units sold and revenue for each product.";
            case RETURNS:
                return "Returned items and the money refunded.";
            case STOCK_LEVELS:
                return "Quantity on hand for every product.";
            case LOW_STOCK:
                return "Only products that need restocking.";
            case INVENTORY_MOVEMENTS:
                return "Stock in, stock out and sales history.";
            default:
                return "Who did what in the system, and when.";
        }
    }

    /** One clickable report choice. */
    private class Tile extends JComponent {

        private final Type t;
        private boolean hover;

        Tile(Type t) {
            this.t = t;
            setPreferredSize(new Dimension(200, 66));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(describe(t));

            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    select(t);
                }

                @Override
                public void mouseEntered(java.awt.event.MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(java.awt.event.MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            boolean on = t == type;
            int w = getWidth() - 1, h = getHeight() - 1;

            g2.setColor(on ? Theme.accentSoft() : Theme.alpha(Theme.control(), hover ? 230 : 150));
            g2.fillRoundRect(0, 0, w, h, 14, 14);

            g2.setColor(on ? Theme.accent() : Theme.alpha(Theme.border(), 220));
            g2.setStroke(new BasicStroke(on ? 2f : 1f));
            g2.drawRoundRect(on ? 1 : 0, on ? 1 : 0, on ? w - 2 : w, on ? h - 2 : h, 14, 14);

            // round marker on the left
            int cy = h / 2;
            g2.setStroke(new BasicStroke(1.6f));
            g2.setColor(on ? Theme.accent() : Theme.muted());
            g2.drawOval(14, cy - 7, 14, 14);

            if (on) {
                g2.fillOval(18, cy - 3, 8, 8);
            }

            g2.setFont(Theme.font(Font.BOLD, 13));
            g2.setColor(Theme.text());
            clipped(g2, t.label, 40, cy - 3, w - 50);

            g2.setFont(Theme.font(Font.PLAIN, 11));
            g2.setColor(Theme.muted());
            clipped(g2, describe(t), 40, cy + 14, w - 50);

            g2.dispose();
        }

        private void clipped(Graphics2D g2, String text, int x, int y, int max) {

            FontMetrics fm = g2.getFontMetrics();

            while (text.length() > 3 && fm.stringWidth(text) > max) {
                text = text.substring(0, text.length() - 2).trim() + "…";
            }

            g2.drawString(text, x, y);
        }
    }

    @Override
    public void onShow() {
        // nothing to load
    }

    private void export() {

        LocalDate from = null, to = null;

        if (type.usesDates) {
            LocalDate[] r = range.range(this);
            if (r == null) return;
            from = r[0];
            to = r[1];
        }

        final LocalDate f = from, t = to;
        final ReportData[] data = new ReportData[1];

        if (!Dialogs.guard(this, () -> data[0] = reports.build(type, f, t))) {
            return;
        }

        if (data[0].rows.isEmpty() && !Dialogs.confirm(this, "No data",
                "This report has no rows for the selected period.\nExport an empty report anyway?", "Export anyway")) {
            return;
        }

        String name = type.name().toLowerCase().replace('_', '-') + "-" + Dates.format(LocalDate.now());
        File file = Dialogs.chooseSave(this, "Export report", name + "." + format.extension, format.extension);

        if (file == null) return;

        if (Dialogs.guard(this, () -> {
            if (format == Format.CSV) exporter.exportCsv(data[0], file);
            else exporter.exportPdf(data[0], file);
        })) {
            lblResult.setText("Saved " + data[0].rows.size() + " rows to " + file.getAbsolutePath());
            setStatus("Export finished.");
        }
    }
}
