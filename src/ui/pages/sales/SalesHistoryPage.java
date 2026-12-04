package src.ui.pages.sales;

import src.ui.pages.Page;

import src.dao.SaleDAO;
import src.model.Sale;
import src.security.Permission;
import src.security.Session;
import src.service.SaleService.PaymentMethod;
import src.ui.Dialogs;
import src.ui.Theme;
import src.ui.Ui;
import src.util.Dates;
import src.util.Money;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;

/** Search, filter and inspect every past sale. */
public class SalesHistoryPage extends Page {

    private static final class Choice {
        final String label;
        final String value;

        Choice(String label, String value) {
            this.label = label;
            this.value = value;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final SaleDAO dao = new SaleDAO();

    private final JTextField txtText = new Ui.PlaceholderField("Receipt no. or cashier", 16);
    private final JTextField txtFrom = Ui.dateField("From date");
    private final JTextField txtTo = Ui.dateField("To date");
    private final JComboBox<Choice> cmbPayment;
    private final JComboBox<Choice> cmbStatus;

    private final Ui.DataTable table = new Ui.DataTable(
            new String[]{"ID", "Receipt", "Date", "Cashier", "Payment", "Total", "Refunded", "Status"},
            new int[]{SwingConstants.CENTER, SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.LEFT,
                    SwingConstants.LEFT, SwingConstants.RIGHT, SwingConstants.RIGHT, SwingConstants.LEFT});

    private final JButton btnDetails = Ui.button("View details", Ui.ButtonKind.SECONDARY);
    private final JButton btnReceipt = Ui.button("Receipt", Ui.ButtonKind.SECONDARY);
    private final JButton btnReturn = Ui.button("Return items", Ui.ButtonKind.SECONDARY);

    public SalesHistoryPage(Nav nav) {

        super(nav, "Sales History", "Look up past sales and open their details.");

        List<Choice> payments = new ArrayList<>();
        payments.add(new Choice("Any payment", null));
        for (PaymentMethod m : PaymentMethod.values()) {
            payments.add(new Choice(m.label, m.name()));
        }
        cmbPayment = Ui.combo(payments.toArray(new Choice[0]));

        cmbStatus = Ui.combo(new Choice[]{
                new Choice("Any status", null),
                new Choice("Completed", Sale.COMPLETED),
                new Choice("Partly refunded", Sale.PARTIALLY_REFUNDED),
                new Choice("Refunded", Sale.REFUNDED)});

        table.hideColumn(0);
        table.setEmptyMessage("No sales match these filters.");
        table.setWidths(140, 130, 120, 120, 100, 100, 130);

        JButton search = Ui.button("Search", Ui.ButtonKind.PRIMARY);
        JButton reset = Ui.button("Reset", Ui.ButtonKind.SECONDARY);

        JPanel filters = Ui.row(8, txtText, txtFrom, txtTo, cmbPayment, cmbStatus, search, reset);

        JPanel actions = Ui.row(8, btnDetails, btnReceipt, btnReturn);
        btnReceipt.setVisible(Session.can(Permission.RECEIPT_VIEW));
        btnReturn.setVisible(Session.can(Permission.RETURN_PROCESS));

        Ui.Card card = card(new BorderLayout(0, 12), 14);
        JPanel top = Ui.panel(new BorderLayout(0, 10));
        top.add(filters, BorderLayout.NORTH);
        top.add(actions, BorderLayout.SOUTH);

        card.add(top, BorderLayout.NORTH);
        card.add(Ui.tableScroll(table), BorderLayout.CENTER);

        setBody(card);

        search.addActionListener(e -> load());
        txtText.addActionListener(e -> load());
        reset.addActionListener(e -> {
            txtText.setText("");
            txtFrom.setText("");
            txtTo.setText("");
            cmbPayment.setSelectedIndex(0);
            cmbStatus.setSelectedIndex(0);
            load();
        });

        btnDetails.addActionListener(e -> withSelected(id -> SaleDetailDialog.show(this, id)));
        btnReceipt.addActionListener(e -> withSelected(id -> nav.go("receipts", id)));
        btnReturn.addActionListener(e -> withSelected(id -> nav.go("returns", id)));

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    withSelected(id -> SaleDetailDialog.show(SalesHistoryPage.this, id));
                }
            }
        });

        table.getSelectionModel().addListSelectionListener(e -> updateButtons());
        updateButtons();
    }

    private void withSelected(java.util.function.Consumer<Integer> action) {

        Object id = table.selectedValue(0);

        if (id == null) {
            Dialogs.warn(this, "Select a sale from the list first.");
            return;
        }

        action.accept((Integer) id);
    }

    private void updateButtons() {

        boolean has = table.getSelectedRow() >= 0;
        btnDetails.setEnabled(has);
        btnReceipt.setEnabled(has);

        Object status = table.selectedValue(7);
        boolean fullyRefunded = status != null && "Refunded".equals(((Ui.Status) status).label);

        btnReturn.setEnabled(has && !fullyRefunded);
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

        if (from != null && to != null && from.isAfter(to)) {
            Dialogs.warn(this, "The \"From\" date must be before the \"To\" date.");
            return;
        }

        SaleDAO.Filter f = new SaleDAO.Filter();
        f.text = txtText.getText();
        f.from = from;
        f.to = to;
        f.payment = ((Choice) cmbPayment.getSelectedItem()).value;
        f.status = ((Choice) cmbStatus.getSelectedItem()).value;

        List<Sale> sales = Dialogs.query(this, () -> dao.search(f), new ArrayList<Sale>());

        List<Object[]> rows = new ArrayList<>();
        BigDecimal net = BigDecimal.ZERO;

        for (Sale s : sales) {

            Ui.Level level = Sale.REFUNDED.equals(s.getStatus()) ? Ui.Level.BAD
                    : Sale.PARTIALLY_REFUNDED.equals(s.getStatus()) ? Ui.Level.WARN : Ui.Level.OK;

            rows.add(new Object[]{s.getId(), s.getReceiptNo(), s.getSaleDate(), s.getCashierName(),
                    PaymentMethod.fromDb(s.getPaymentMethod()).label, s.getTotal(), s.getRefundedTotal(),
                    new Ui.Status(s.getStatusLabel(), level)});

            net = net.add(s.getNetTotal());
        }

        table.setRows(rows);

        setStatus(sales.isEmpty() ? "No sales found."
                : "Showing " + sales.size() + (sales.size() == 1 ? " sale" : " sales")
                + (sales.size() >= f.limit ? " (the most recent " + f.limit + ")" : "")
                + "  ·  Net revenue " + Money.format(net));

        updateButtons();
    }
}
