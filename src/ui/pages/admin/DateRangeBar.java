package src.ui.pages.admin;

import src.ui.Dialogs;
import src.ui.Ui;
import src.util.Dates;

import java.awt.*;
import java.time.LocalDate;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Quick ranges (Today, Last 7 days ...) plus two editable dates. */
final class DateRangeBar extends JPanel {

    private enum Preset {
        TODAY("Today"), WEEK("Last 7 days"), MONTH30("Last 30 days"), THIS_MONTH("This month"),
        LAST_MONTH("Last month"), THIS_YEAR("This year"), CUSTOM("Custom range");

        final String label;

        Preset(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final JComboBox<Preset> cmbPreset = Ui.combo(Preset.values());
    private final JTextField txtFrom = Ui.dateField("From");
    private final JTextField txtTo = Ui.dateField("To");
    private boolean filling = false;

    DateRangeBar() {

        super(new FlowLayout(FlowLayout.LEFT, 6, 0));
        setOpaque(false);

        cmbPreset.setPreferredSize(new Dimension(132, 36));
        cmbPreset.setSelectedItem(Preset.MONTH30);
        applyPreset();

        add(cmbPreset);
        add(txtFrom);
        add(new JLabel(" to "));
        add(txtTo);

        cmbPreset.addActionListener(e -> applyPreset());

        DocumentListener custom = new DocumentListener() {
            private void edited() {
                if (!filling) {
                    cmbPreset.setSelectedItem(Preset.CUSTOM);
                }
            }

            public void insertUpdate(DocumentEvent e) { edited(); }
            public void removeUpdate(DocumentEvent e) { edited(); }
            public void changedUpdate(DocumentEvent e) { edited(); }
        };

        txtFrom.getDocument().addDocumentListener(custom);
        txtTo.getDocument().addDocumentListener(custom);
    }

    private void applyPreset() {

        Preset p = (Preset) cmbPreset.getSelectedItem();
        LocalDate today = LocalDate.now();
        LocalDate from = null;
        LocalDate to = today;

        switch (p) {
            case TODAY: from = today; break;
            case WEEK: from = today.minusDays(6); break;
            case MONTH30: from = today.minusDays(29); break;
            case THIS_MONTH: from = today.withDayOfMonth(1); break;
            case LAST_MONTH:
                from = today.minusMonths(1).withDayOfMonth(1);
                to = today.withDayOfMonth(1).minusDays(1);
                break;
            case THIS_YEAR: from = today.withDayOfYear(1); break;
            default: return;
        }

        filling = true;
        txtFrom.setText(Dates.format(from));
        txtTo.setText(Dates.format(to));
        filling = false;
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        cmbPreset.setEnabled(enabled);
        txtFrom.setEnabled(enabled);
        txtTo.setEnabled(enabled);
    }

    /** Returns {from, to}, or null (after telling the user) when the dates are not valid. */
    LocalDate[] range(Component parent) {

        LocalDate from = Dates.parse(txtFrom.getText());
        LocalDate to = Dates.parse(txtTo.getText());

        if (from == null || to == null) {
            Dialogs.warn(parent, "Please enter both dates like 2026-11-29.");
            return null;
        }

        if (from.isAfter(to)) {
            Dialogs.warn(parent, "The first date must be on or before the second date.");
            return null;
        }

        return new LocalDate[]{from, to};
    }
}
