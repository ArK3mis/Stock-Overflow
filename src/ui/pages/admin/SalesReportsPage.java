package src.ui.pages.admin;

import src.ui.pages.Page;

import src.security.Permission;
import src.security.Session;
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

/** Sales summaries (daily / weekly / monthly), transactions, product sales and returns. */
public class SalesReportsPage extends Page {

    static final Type[] SALES_TYPES = {
            Type.SALES_DAILY, Type.SALES_WEEKLY, Type.SALES_MONTHLY,
            Type.SALES_TRANSACTIONS, Type.PRODUCT_SALES, Type.RETURNS};

    private final ReportService reports = new ReportService();
    private final ExportService exporter = new ExportService();

    private final JComboBox<Type> cmbType = Ui.combo(SALES_TYPES);
    private final DateRangeBar range = new DateRangeBar();
    private final JPanel summaryRow = Ui.panel(new Ui.WrapLayout(FlowLayout.LEFT, 0, 4));
    private final JLabel note = Ui.label(" ", Font.PLAIN, 12, Theme.muted());
    private final JScrollPane tableHolder = new JScrollPane();
    private final JButton btnCsv = Ui.button("Export CSV", Ui.ButtonKind.SECONDARY);
    private final JButton btnPdf = Ui.button("Export PDF", Ui.ButtonKind.SECONDARY);

    private ReportData current;

    public SalesReportsPage(Nav nav) {

        super(nav, "Sales Reports", "Revenue, discounts, refunds and profit for any period.");

        cmbType.setPreferredSize(new Dimension(230, 36));

        JButton generate = Ui.button("Generate report", Ui.ButtonKind.PRIMARY);
        generate.addActionListener(e -> generate());

        boolean canExport = Session.can(Permission.REPORT_EXPORT);
        btnCsv.setVisible(canExport);
        btnPdf.setVisible(canExport);
        btnCsv.setEnabled(false);
        btnPdf.setEnabled(false);

        cmbType.addActionListener(e -> range.setEnabled(((Type) cmbType.getSelectedItem()).usesDates));

        Ui.styleScroll(tableHolder);
        tableHolder.setBorder(BorderFactory.createLineBorder(Theme.border(), 1));

        JPanel controls = Ui.row(8, cmbType, range, generate);

        // Export actions live in the page header so the filter row never overflows
        addAction(btnCsv);
        addAction(btnPdf);

        JPanel summaryBlock = Ui.column();
        summaryRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        note.setAlignmentX(Component.LEFT_ALIGNMENT);
        summaryBlock.add(summaryRow);
        summaryBlock.add(note);

        JPanel top = Ui.panel(new BorderLayout(0, 12));
        top.add(controls, BorderLayout.NORTH);
        top.add(summaryBlock, BorderLayout.SOUTH);

        Ui.Card card = card(new BorderLayout(0, 12), 14);
        card.add(top, BorderLayout.NORTH);
        card.add(tableHolder, BorderLayout.CENTER);
        setBody(card);

        btnCsv.addActionListener(e -> export("csv"));
        btnPdf.addActionListener(e -> export("pdf"));

        showEmpty();
    }

    private void showEmpty() {
        Ui.DataTable empty = new Ui.DataTable(new String[]{" "}, new int[]{SwingConstants.LEFT});
        empty.setEmptyMessage("Choose a report and a period, then press \"Generate report\".");
        tableHolder.setViewportView(empty);
    }

    @Override
    public void onShow() {
        if (current == null) {
            generate();
        }
    }

    private void generate() {

        Type type = (Type) cmbType.getSelectedItem();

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

        show(data[0]);
    }

    private void show(ReportData data) {

        current = data;

        int cols = data.columns.size();
        int[] aligns = new int[cols];
        for (int i = 0; i < cols; i++) {
            aligns[i] = data.isNumeric(i) ? SwingConstants.RIGHT : SwingConstants.LEFT;
        }

        Ui.DataTable table = new Ui.DataTable(data.columns.toArray(new String[0]), aligns);
        table.setEmptyMessage("No data for this period.");
        table.setRows(data.rows);
        tableHolder.setViewportView(table);

        summaryRow.removeAll();
        for (Object[] s : data.summary) {
            JPanel m = Ui.column();
            m.setBorder(new javax.swing.border.EmptyBorder(0, 0, 4, 36));
            m.add(Ui.caption(String.valueOf(s[0]).toUpperCase(), Theme.muted()));
            m.add(Box.createVerticalStrut(3));
            m.add(Ui.label(ReportData.display(s[1]), Font.BOLD, 16, Theme.text()));
            summaryRow.add(m);
        }
        summaryRow.revalidate();
        summaryRow.repaint();

        note.setText(data.note == null || data.note.isEmpty() ? " " : data.note);

        btnCsv.setEnabled(true);
        btnPdf.setEnabled(true);

        setStatus(data.rows.size() + (data.rows.size() == 1 ? " row" : " rows")
                + (data.subtitle == null || data.subtitle.isEmpty() ? "" : "  ·  " + data.subtitle));
    }

    private void export(String format) {

        if (current == null) return;

        String name = current.title.toLowerCase().replaceAll("[^a-z0-9]+", "-") + "-" + Dates.format(LocalDate.now());
        File file = Dialogs.chooseSave(this, "Export report", name + "." + format, format);

        if (file == null) return;

        if (Dialogs.guard(this, () -> {
            if (format.equals("csv")) exporter.exportCsv(current, file);
            else exporter.exportPdf(current, file);
        })) {
            Dialogs.info(this, "Report exported", "Saved to:\n" + file.getAbsolutePath());
        }
    }
}
