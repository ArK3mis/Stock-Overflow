package src.ui.pages.sales;

import src.ui.pages.Page;

import src.dao.SaleDAO;
import src.model.Sale;
import src.model.SaleItem;
import src.model.SaleReturn;
import src.service.ReturnService;
import src.service.SaleService.PaymentMethod;
import src.ui.Dialogs;
import src.ui.Theme;
import src.ui.Ui;
import src.util.Dates;
import src.util.Money;

import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.List;
import javax.swing.*;

/** Returns and refunds are recorded against the ORIGINAL sale; the sale itself is never edited. */
public class ReturnsPage extends Page {

    private enum View {
        NEW("New return"), HISTORY("Return history");

        final String label;

        View(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final SaleDAO dao = new SaleDAO();
    private final ReturnService service = new ReturnService();

    private final CardLayout views = new CardLayout();
    private final JPanel viewPanel = Ui.panel(views);

    // ---- new return ----
    private final JTextField txtReceipt = new Ui.PlaceholderField("Receipt number, e.g. SO-20261129-00001", 24);
    private final JLabel lblSale = Ui.label("Find the sale to return items from.", Font.PLAIN, 13, Theme.muted());
    private final Ui.DataTable itemTable = new Ui.DataTable(
            new String[]{"ID", "Product", "Bought", "Returned", "Paid", "Return now"},
            new int[]{SwingConstants.CENTER, SwingConstants.LEFT, SwingConstants.CENTER, SwingConstants.CENTER,
                    SwingConstants.RIGHT, SwingConstants.CENTER});
    private final JSpinner spnQty = new Ui.QuantitySpinner(new SpinnerNumberModel(0, 0, 0, 1));
    private final JTextField txtReason = new Ui.PlaceholderField("Reason for the return (required)", 24);
    private final JComboBox<PaymentMethod> cmbRefund = Ui.combo(PaymentMethod.values());
    private final JCheckBox chkRestock = Ui.checkBox("Put returned items back in stock");
    private final JLabel lblRefund = Ui.label("Refund: " + Money.format(BigDecimal.ZERO), Font.BOLD, 16, Theme.text());
    private final JButton btnProcess = Ui.button("Process refund", Ui.ButtonKind.PRIMARY);

    private Sale sale;
    private final Map<Integer, Integer> chosen = new LinkedHashMap<>();   // sale item id -> qty
    private boolean updatingSpinner;

    // ---- history ----
    private final JTextField txtHistorySearch = new Ui.PlaceholderField("Return or receipt number", 18);
    private final Ui.DataTable historyTable = new Ui.DataTable(
            new String[]{"Return", "Date", "Receipt", "Processed by", "Reason", "Refund via", "Refund"},
            new int[]{SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.LEFT,
                    SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.RIGHT});

    public ReturnsPage(Nav nav) {

        super(nav, "Returns & Refunds", "Record returned items and refund the customer. Stock and history stay accurate.");

        Ui.Segmented<View> toggle = new Ui.Segmented<>(View.values(), View.NEW, 130, v -> {
            views.show(viewPanel, v.name());
            if (v == View.HISTORY) loadHistory();
        });
        addAction(toggle);

        viewPanel.add(buildNewReturn(), View.NEW.name());
        viewPanel.add(buildHistory(), View.HISTORY.name());

        setBody(viewPanel);
        refreshForm();
    }

    // -----------------------------------------------------
    // NEW RETURN
    // -----------------------------------------------------

    private JComponent buildNewReturn() {

        itemTable.hideColumn(0);
        itemTable.setEmptyMessage("Nothing loaded yet.");
        itemTable.setWidths(220, 70, 80, 100, 90);
        chkRestock.setSelected(true);

        JButton find = Ui.button("Find sale", Ui.ButtonKind.PRIMARY);
        find.addActionListener(e -> find());
        txtReceipt.addActionListener(e -> find());

        Ui.Card card = card(new BorderLayout(0, 12), 14);

        JPanel top = Ui.column();
        JPanel findRow = Ui.row(8, txtReceipt, find);
        findRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblSale.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.add(findRow);
        top.add(Box.createVerticalStrut(8));
        top.add(lblSale);

        spnQty.setPreferredSize(new Dimension(84, 34));
        JPanel qtyRow = Ui.row(8, Ui.label("Quantity to return for the selected item", Font.PLAIN, 12, Theme.muted()), spnQty);

        JPanel middle = Ui.panel(new BorderLayout(0, 8));
        middle.add(Ui.tableScroll(itemTable), BorderLayout.CENTER);
        middle.add(qtyRow, BorderLayout.SOUTH);

        // bottom: reason, refund method, restock, total, button
        JPanel form = Ui.panel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(0, 0, 8, 10);
        g.gridy = 0;
        g.gridx = 0;
        g.weightx = 0.6;
        form.add(Ui.field("REASON", txtReason), g);
        g.gridx = 1;
        g.weightx = 0.4;
        g.insets = new Insets(0, 0, 8, 0);
        form.add(Ui.field("REFUND PAID VIA", cmbRefund), g);

        JPanel last = Ui.panel(new BorderLayout(12, 0));
        last.add(chkRestock, BorderLayout.WEST);
        JPanel total = Ui.row(14, lblRefund, btnProcess);
        last.add(total, BorderLayout.EAST);

        JPanel south = Ui.panel(new BorderLayout(0, 4));
        south.add(form, BorderLayout.NORTH);
        south.add(last, BorderLayout.SOUTH);

        card.add(top, BorderLayout.NORTH);
        card.add(middle, BorderLayout.CENTER);
        card.add(south, BorderLayout.SOUTH);

        itemTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) syncSpinner();
        });

        spnQty.addChangeListener(e -> {
            if (updatingSpinner || itemTable.getSelectedRow() < 0) return;
            int itemId = (Integer) itemTable.selectedValue(0);
            int qty = (Integer) spnQty.getValue();
            if (qty > 0) chosen.put(itemId, qty); else chosen.remove(itemId);
            reloadItems(itemId);
        });

        btnProcess.addActionListener(e -> process());

        return card;
    }

    private void find() {

        String number = txtReceipt.getText().trim();

        if (number.isEmpty()) {
            Dialogs.warn(this, "Enter the receipt number printed on the customer's receipt.");
            return;
        }

        Sale found = Dialogs.query(this, () -> dao.findByReceiptNo(number), null);

        if (found == null) {
            Dialogs.warn(this, "No sale was found with receipt number \"" + number + "\".");
            return;
        }

        load(found.getId());
    }

    private void load(int saleId) {

        sale = Dialogs.query(this, () -> dao.findById(saleId), null);
        chosen.clear();

        if (sale != null) {
            txtReceipt.setText(sale.getReceiptNo());
            cmbRefund.setSelectedItem(PaymentMethod.fromDb(sale.getPaymentMethod()));
            txtReason.setText("");
        }

        reloadItems(-1);
    }

    private SaleItem item(int id) {
        for (SaleItem i : sale.getItems()) if (i.getId() == id) return i;
        return null;
    }

    private void reloadItems(int keepSelected) {

        List<Object[]> rows = new ArrayList<>();

        if (sale != null) {
            for (SaleItem i : sale.getItems()) {
                rows.add(new Object[]{i.getId(), i.getProductName(), i.getQuantity(), i.getReturnedQty(),
                        i.getLineTotal(), chosen.getOrDefault(i.getId(), 0)});
            }
        }

        itemTable.setRows(rows);

        for (int r = 0; r < itemTable.getRowCount(); r++) {
            if ((Integer) itemTable.valueAt(r, 0) == keepSelected) {
                itemTable.setRowSelectionInterval(r, r);
            }
        }

        refreshForm();
    }

    private void syncSpinner() {

        updatingSpinner = true;

        if (sale == null || itemTable.getSelectedRow() < 0) {
            spnQty.setModel(new SpinnerNumberModel(0, 0, 0, 1));
            spnQty.setEnabled(false);
        } else {
            SaleItem i = item((Integer) itemTable.selectedValue(0));
            int max = i.getReturnableQty();
            spnQty.setModel(new SpinnerNumberModel((int) chosen.getOrDefault(i.getId(), 0), 0, max, 1));
            spnQty.setEnabled(max > 0);
        }

        updatingSpinner = false;
    }

    private BigDecimal refundTotal() {

        BigDecimal total = BigDecimal.ZERO;

        for (Map.Entry<Integer, Integer> e : chosen.entrySet()) {
            total = total.add(ReturnService.refundFor(item(e.getKey()), e.getValue()));
        }

        return Money.round(total);
    }

    private void refreshForm() {

        if (sale == null) {
            lblSale.setText("Find the sale to return items from.");
        } else {
            lblSale.setText(sale.getReceiptNo() + "  ·  " + Dates.format(sale.getSaleDate()) + "  ·  Total "
                    + Money.format(sale.getTotal()) + "  ·  " + sale.getStatusLabel());
        }

        BigDecimal refund = refundTotal();
        lblRefund.setText("Refund: " + Money.format(refund));
        btnProcess.setEnabled(sale != null && refund.signum() > 0);
        syncSpinner();

        setStatus(sale == null ? " "
                : "Choose how many of each item come back. The refund uses the price actually paid, after any discount.");
    }

    private void process() {

        String reason = txtReason.getText();
        PaymentMethod method = (PaymentMethod) cmbRefund.getSelectedItem();
        boolean restock = chkRestock.isSelected();
        BigDecimal refund = refundTotal();

        if (reason.trim().isEmpty()) {
            Dialogs.warn(this, "Please enter the reason for the return.");
            txtReason.requestFocusInWindow();
            return;
        }

        if (!Dialogs.confirm(this, "Process this refund?",
                "Refund " + Money.format(refund) + " via " + method.label + " for " + sale.getReceiptNo() + "?\n"
                        + (restock ? "The returned items will go back into stock."
                        : "The returned items will NOT be added back to stock.")
                        + "\nThis cannot be undone.", "Process refund")) {
            return;
        }

        final int saleId = sale.getId();
        final SaleReturn[] done = new SaleReturn[1];

        boolean ok = Dialogs.guard(this, () -> done[0] = service.processReturn(
                saleId, new LinkedHashMap<>(chosen), reason, restock, method));

        if (ok && done[0] != null) {
            Dialogs.info(this, "Refund recorded", "Return " + done[0].getReturnNo() + "\nRefund "
                    + Money.format(done[0].getRefundTotal()) + " via " + method.label + ".");
            load(saleId);
        } else {
            load(saleId);     // numbers may have changed
        }
    }

    // -----------------------------------------------------
    // HISTORY
    // -----------------------------------------------------

    private JComponent buildHistory() {

        historyTable.setEmptyMessage("No returns have been recorded.");
        historyTable.setWidths(140, 120, 150, 120, 220, 110, 100);

        JButton search = Ui.button("Search", Ui.ButtonKind.PRIMARY);
        search.addActionListener(e -> loadHistory());
        txtHistorySearch.addActionListener(e -> loadHistory());

        Ui.Card card = card(new BorderLayout(0, 12), 14);
        card.add(Ui.row(8, txtHistorySearch, search), BorderLayout.NORTH);
        card.add(Ui.tableScroll(historyTable), BorderLayout.CENTER);

        return card;
    }

    private void loadHistory() {

        List<SaleReturn> returns = Dialogs.query(this,
                () -> dao.searchReturns(txtHistorySearch.getText(), (LocalDate) null, (LocalDate) null, 500),
                new ArrayList<SaleReturn>());

        List<Object[]> rows = new ArrayList<>();
        for (SaleReturn r : returns) {
            rows.add(new Object[]{r.getReturnNo(), r.getReturnDate(), r.getReceiptNo(), r.getProcessedBy(),
                    r.getReason(), PaymentMethod.fromDb(r.getRefundMethod()).label, r.getRefundTotal()});
        }

        historyTable.setRows(rows);
        setStatus(returns.size() + (returns.size() == 1 ? " return" : " returns"));
    }

    // -----------------------------------------------------
    // PAGE
    // -----------------------------------------------------

    @Override
    public void onShow() {
        if (sale != null) load(sale.getId());
    }

    @Override
    public void open(Object argument) {
        if (argument instanceof Integer) {
            views.show(viewPanel, View.NEW.name());
            load((Integer) argument);
        }
    }
}
