package src.ui.pages.inventory;

import src.ui.pages.Page;

import src.dao.InventoryLogDAO;
import src.model.InventoryLog;
import src.ui.Dialogs;
import src.ui.Ui;
import src.util.Dates;

import java.awt.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;

/** Every change to stock: stock in/out, sales, returns and manual adjustments. */
public class InventoryLogsPage extends Page {

    private static final class Choice {
        final String label, value;

        Choice(String label, String value) {
            this.label = label;
            this.value = value;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final InventoryLogDAO dao = new InventoryLogDAO();

    private final JTextField txtText = new Ui.PlaceholderField("Product, reference or user", 18);
    private final JTextField txtFrom = Ui.dateField("From date");
    private final JTextField txtTo = Ui.dateField("To date");
    private final JComboBox<Choice> cmbType = Ui.combo(new Choice[]{
            new Choice("All changes", null),
            new Choice("Opening stock", InventoryLog.INITIAL),
            new Choice("Stock in", InventoryLog.STOCK_IN),
            new Choice("Stock out", InventoryLog.STOCK_OUT),
            new Choice("Sales", InventoryLog.SALE),
            new Choice("Returns", InventoryLog.RETURN),
            new Choice("Adjustments", InventoryLog.ADJUSTMENT)});

    private final Ui.DataTable table = new Ui.DataTable(
            new String[]{"Date", "Product", "Type", "Change", "Before", "After", "Reference", "By", "Note"},
            new int[]{SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.CENTER,
                    SwingConstants.CENTER, SwingConstants.CENTER, SwingConstants.LEFT, SwingConstants.LEFT,
                    SwingConstants.LEFT});

    public InventoryLogsPage(Nav nav) {

        super(nav, "Inventory Logs", "A permanent record of every stock movement.");

        table.setEmptyMessage("No stock movements match these filters.");
        table.setWidths(120, 190, 100, 70, 70, 70, 130, 90, 220);

        JButton search = Ui.button("Search", Ui.ButtonKind.PRIMARY);
        JButton reset = Ui.button("Reset", Ui.ButtonKind.SECONDARY);

        Ui.Card card = card(new BorderLayout(0, 12), 14);
        card.add(Ui.row(8, txtText, cmbType, txtFrom, txtTo, search, reset), BorderLayout.NORTH);
        card.add(Ui.tableScroll(table), BorderLayout.CENTER);
        setBody(card);

        search.addActionListener(e -> load());
        txtText.addActionListener(e -> load());
        reset.addActionListener(e -> {
            txtText.setText("");
            txtFrom.setText("");
            txtTo.setText("");
            cmbType.setSelectedIndex(0);
            load();
        });
    }

    @Override
    public void onShow() {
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

        String type = ((Choice) cmbType.getSelectedItem()).value;

        List<InventoryLog> logs = Dialogs.query(this,
                () -> dao.search(txtText.getText(), type, from, to, 1000), new ArrayList<InventoryLog>());

        List<Object[]> rows = new ArrayList<>();

        for (InventoryLog l : logs) {
            rows.add(new Object[]{l.getCreatedAt(), l.getProductName(), InventoryLog.label(l.getChangeType()),
                    l.getQuantityChange(), l.getQuantityBefore(), l.getQuantityAfter(),
                    l.getReference() == null ? "" : l.getReference(),
                    l.getUsername() == null ? "" : l.getUsername(),
                    l.getNote() == null ? "" : l.getNote()});
        }

        table.setRows(rows);
        setStatus(logs.isEmpty() ? "No records found."
                : "Showing " + logs.size() + (logs.size() >= 1000 ? " (the most recent 1000)" : " records")
                + ". Records cannot be edited or deleted.");
    }
}
