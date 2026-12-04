package src.ui.pages.admin;

import src.ui.pages.Page;

import src.dao.ActivityLogDAO;
import src.model.ActivityLog;
import src.security.Permission;
import src.security.Session;
import src.ui.Dialogs;
import src.ui.Ui;
import src.util.Dates;

import java.awt.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;

/** Who did what and when: sign-ins, sales, product and stock changes, admin actions. */
public class ActivityLogsPage extends Page {

    private static final String ALL = "All actions";

    private final ActivityLogDAO dao = new ActivityLogDAO();

    private final JTextField txtText = new Ui.PlaceholderField("User or details", 18);
    private final JTextField txtFrom = Ui.dateField("From date");
    private final JTextField txtTo = Ui.dateField("To date");
    private final JComboBox<String> cmbAction = Ui.combo(new String[]{ALL});

    private final Ui.DataTable table = new Ui.DataTable(
            new String[]{"Date", "User", "Action", "Details"},
            new int[]{SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.LEFT});

    public ActivityLogsPage(Nav nav) {

        super(nav, "Activity Logs", "A permanent record of important actions in the system.");

        table.setEmptyMessage("No activity matches these filters.");
        table.setWidths(140, 120, 170, 520);

        cmbAction.setPreferredSize(new Dimension(200, 36));

        JButton search = Ui.button("Search", Ui.ButtonKind.PRIMARY);
        JButton reset = Ui.button("Reset", Ui.ButtonKind.SECONDARY);

        Ui.Card card = card(new BorderLayout(0, 12), 14);
        card.add(Ui.row(8, txtText, cmbAction, txtFrom, txtTo, search, reset), BorderLayout.NORTH);
        card.add(Ui.tableScroll(table), BorderLayout.CENTER);
        setBody(card);

        search.addActionListener(e -> load());
        txtText.addActionListener(e -> load());
        reset.addActionListener(e -> {
            txtText.setText("");
            txtFrom.setText("");
            txtTo.setText("");
            cmbAction.setSelectedIndex(0);
            load();
        });
    }

    @Override
    public void onShow() {

        Session.require(Permission.ACTIVITY_LOG_VIEW);

        Object current = cmbAction.getSelectedItem();

        List<String> actions = Dialogs.query(this, dao::distinctActions, new ArrayList<String>());

        cmbAction.removeAllItems();
        cmbAction.addItem(ALL);

        for (String a : actions) {
            cmbAction.addItem(a);
        }

        if (current != null) {
            cmbAction.setSelectedItem(current);
        }

        load();
    }

    private void load() {

        LocalDate from = Dates.parse(txtFrom.getText());
        LocalDate to = Dates.parse(txtTo.getText());

        if ((!txtFrom.getText().trim().isEmpty() && from == null)
                || (!txtTo.getText().trim().isEmpty() && to == null)) {
            Dialogs.warn(this, "Please enter dates like 2026-11-29.");
            return;
        }

        String action = (String) cmbAction.getSelectedItem();

        if (action == null || ALL.equals(action)) {
            action = null;
        }

        final String actionFilter = action;

        List<ActivityLog> logs = Dialogs.query(this,
                () -> dao.search(txtText.getText(), actionFilter, from, to, 1000), new ArrayList<ActivityLog>());

        List<Object[]> rows = new ArrayList<>();

        for (ActivityLog l : logs) {
            rows.add(new Object[]{l.getCreatedAt(), l.getUsername() == null ? "" : l.getUsername(),
                    l.getAction(), l.getDetails() == null ? "" : l.getDetails()});
        }

        table.setRows(rows);
        setStatus(logs.isEmpty() ? "No records found."
                : "Showing " + logs.size() + (logs.size() >= 1000 ? " (the most recent 1000)" : " records")
                + ". Records cannot be edited or deleted.");
    }
}
