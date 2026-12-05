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
    private final JTextField txtReceipt = new Ui.PlaceholderField("Search receipt number or cashier", 24);
    private final JLabel lblSale = Ui.label("Pick a sale from the list to return items from.", Font.PLAIN, 13, Theme.muted());
    private final Ui.DataTable salesTable = new Ui.DataTable(
            new String[]{"ID", "Receipt", "Date", "Cashier", "Payment", "Total", "Refunded", "Status"},
            new int[]{SwingConstants.CENTER, SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.LEFT,
                    SwingConstants.LEFT, SwingConstants.RIGHT, SwingConstants.RIGHT, SwingConstants.LEFT});
    private final JLabel lblListTitle = Ui.label("Sales from the last " + ReturnService.RETURN_WINDOW_DAYS
            + " days (only these can be refunded)", Font.BOLD, 13, Theme.text());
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
    private boolean withinWindow = true;
    private boolean updatingList;
    private boolean quiet;          // true while the page refreshes itself (no repeat pop-ups)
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

        salesTable.hideColumn(0);
        salesTable.setEmptyMessage("No sales in the last " + ReturnService.RETURN_WINDOW_DAYS + " days.");
        salesTable.setWidths(150, 130, 120, 100, 100, 100, 130);

        JButton find = Ui.button("Search", Ui.ButtonKind.PRIMARY);
        JButton showAll = Ui.button("Show all", Ui.ButtonKind.SECONDARY);
        find.addActionListener(e -> find());
        txtReceipt.addActionListener(e -> find());
        showAll.addActionListener(e -> {
            txtReceipt.setText("");
            loadRecent(null);
        });

        Ui.Card card = card(new BorderLayout(0, 12), 14);

        JPanel top = Ui.column();
        JPanel findRow = Ui.row(8, txtReceipt, find, showAll);
        findRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblListTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblSale.setAlignmentX(Component.LEFT_ALIGNMENT);

        JScrollPane salesScroll = Ui.tableScroll(salesTable);
        salesScroll.setPreferredSize(new Dimension(100, 150));
        salesScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 150));
        salesScroll.setAlignmentX(Component.LEFT_ALIGNMENT);

        top.add(findRow);
        top.add(Box.createVerticalStrut(10));
        top.add(lblListTitle);
        top.add(Box.createVerticalStrut(6));
        top.add(salesScroll);
        top.add(Box.createVerticalStrut(8));
        top.add(lblSale);

        spnQty.setPreferredSize(new Dimension(84, 34));
        JPanel qtyRow = Ui.row(8, Ui.label("Quantity to return for the selected item", Font.PLAIN, 12, Theme.muted()), spnQty);

        JPanel middle = Ui.panel(new BorderLayout(0, 8));
        JScrollPane itemScroll = Ui.tableScroll(itemTable);
        itemScroll.setPreferredSize(new Dimension(100, 190));   // always room for several products
        middle.add(itemScroll, BorderLayout.CENTER);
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

        salesTable.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || updatingList) return;
            Object id = salesTable.selectedValue(0);
            if (id != null && (sale == null || sale.getId() != (Integer) id)) {
                load((Integer) id);
            }
        });

        btnProcess.addActionListener(e -> process());

        // On a small window the whole form scrolls instead of squeezing the product table
        return scrollable(card);
    }

    /**
     * Search box: an exact receipt number opens that sale straight away (even an old one, which then
     * shows the "past refund window" notice). Anything else filters the list below.
     */
    private void find() {

        String text = txtReceipt.getText().trim();

        if (text.isEmpty()) {
            loadRecent(null);
            return;
        }

        Sale exact = Dialogs.query(this, () -> dao.findByReceiptNo(text), null);

        if (exact != null) {
            loadRecent(null);
            load(exact.getId());
            return;
        }

        List<Sale> found = loadRecent(text);

        if (found.isEmpty()) {
            Dialogs.warn(this, "No sale from the last " + ReturnService.RETURN_WINDOW_DAYS
                    + " days matches \"" + text + "\".");
        }
    }

    /** Fills the list with every sale from the last 7 days (optionally filtered by text). */
    private List<Sale> loadRecent(String text) {

        List<Sale> sales = Dialogs.query(this,
                () -> dao.withinDays(ReturnService.RETURN_WINDOW_DAYS, text, 500), new ArrayList<Sale>());

        List<Object[]> rows = new ArrayList<>();

        for (Sale s : sales) {

            Ui.Level level = Sale.REFUNDED.equals(s.getStatus()) ? Ui.Level.BAD
                    : Sale.PARTIALLY_REFUNDED.equals(s.getStatus()) ? Ui.Level.WARN : Ui.Level.OK;

            rows.add(new Object[]{s.getId(), s.getReceiptNo(), s.getSaleDate(), s.getCashierName(),
                    PaymentMethod.fromDb(s.getPaymentMethod()).label, s.getTotal(), s.getRefundedTotal(),
                    new Ui.Status(s.getStatusLabel(), level)});
        }

        updatingList = true;
        salesTable.setRows(rows);

        if (sale != null) {
            for (int r = 0; r < salesTable.getRowCount(); r++) {
                if ((Integer) salesTable.valueAt(r, 0) == sale.getId()) {
                    salesTable.setRowSelectionInterval(r, r);
                }
            }
        }

        updatingList = false;

        lblListTitle.setText((text == null ? "Sales from the last " : "Matching sales from the last ")
                + ReturnService.RETURN_WINDOW_DAYS + " days (" + sales.size() + ")  -  only these can be refunded");

        return sales;
    }

    private void load(int saleId) {

        sale = Dialogs.query(this, () -> dao.findById(saleId), null);
        withinWindow = ReturnService.isWithinWindow(sale);
        chosen.clear();

        if (sale != null) {
            txtReceipt.setText(sale.getReceiptNo());
            cmbRefund.setSelectedItem(PaymentMethod.fromDb(sale.getPaymentMethod()));
            txtReason.setText("");
        }

        reloadItems(-1);

        if (sale != null && !withinWindow && !quiet) {
            Dialogs.warn(this, sale.getReceiptNo() + " was sold more than " + ReturnService.RETURN_WINDOW_DAYS
                    + " days ago, so it can no longer be returned or refunded.");
        }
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
            spnQty.setModel(new SpinnerNumberModel((int) chosen.getOrDefault(i.getId(), 0), 0,
                    withinWindow ? max : 0, 1));
            spnQty.setEnabled(max > 0 && withinWindow);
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
            lblSale.setText("Pick a sale from the list to return items from.");
        } else {
            lblSale.setText(sale.getReceiptNo() + "  ·  " + Dates.format(sale.getSaleDate()) + "  ·  Total "
                    + Money.format(sale.getTotal()) + "  ·  " + sale.getStatusLabel()
                    + (withinWindow ? "" : "  ·  PAST THE " + ReturnService.RETURN_WINDOW_DAYS + "-DAY REFUND WINDOW"));
        }

        BigDecimal refund = refundTotal();
        lblRefund.setText("Refund: " + Money.format(refund));
        btnProcess.setEnabled(sale != null && withinWindow && refund.signum() > 0);
        syncSpinner();

        setStatus(sale == null ? " "
                : !withinWindow ? "This sale is outside the refund window."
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

        loadRecent(null);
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
        loadRecent(null);
        quiet = true;
        try {
            if (sale != null) load(sale.getId());
        } finally {
            quiet = false;
        }
    }

    @Override
    public void open(Object argument) {
        if (argument instanceof Integer) {
            views.show(viewPanel, View.NEW.name());
            load((Integer) argument);
            loadRecent(null);
        }
    }
}
