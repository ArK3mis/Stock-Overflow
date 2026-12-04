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

    private final JComboBox<Type> cmbType = Ui.combo(Type.values());
    private final DateRangeBar range = new DateRangeBar();
    private Format format = Format.CSV;
    private final JLabel lblResult = Ui.label(" ", Font.PLAIN, 13, Theme.muted());

    public ExportReportsPage(Nav nav) {

        super(nav, "Export Reports", "Save a report as a file you can open, share or print.");

        cmbType.setPreferredSize(new Dimension(300, 38));

        JButton export = Ui.button("Export report…", Ui.ButtonKind.PRIMARY);
        export.addActionListener(e -> export());

        cmbType.addActionListener(e -> range.setEnabled(((Type) cmbType.getSelectedItem()).usesDates));

        Ui.Segmented<Format> formatToggle = new Ui.Segmented<>(Format.values(), Format.CSV, 150, f -> format = f);

        JPanel form = Ui.column();
        form.add(Ui.field("REPORT", cmbType));
        form.add(Box.createVerticalStrut(16));
        form.add(captionAbove("PERIOD", range));
        form.add(Box.createVerticalStrut(16));
        form.add(captionAbove("FILE FORMAT", formatToggle));
        form.add(Box.createVerticalStrut(22));
        JPanel actionRow = Ui.row(0, export);
        actionRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(actionRow);
        form.add(Box.createVerticalStrut(14));
        lblResult.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(lblResult);

        Ui.Card card = card(new BorderLayout(), 18);
        card.setBorder(new EmptyBorder(22, 26, 22, 26));
        card.add(form, BorderLayout.NORTH);

        JPanel holder = Ui.panel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        card.setPreferredSize(new Dimension(560, card.getPreferredSize().height));
        holder.add(card);

        setBody(holder);
    }

    private static JPanel captionAbove(String caption, JComponent c) {
        JPanel p = Ui.column();
        p.add(Ui.caption(caption, Theme.muted()));
        p.add(Box.createVerticalStrut(5));
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(c);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    @Override
    public void onShow() {
        // nothing to load
    }

    private void export() {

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
