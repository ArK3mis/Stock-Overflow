package src.ui.pages.sales;

import src.dao.SaleDAO;
import src.model.Sale;
import src.model.SaleItem;
import src.model.SaleReturn;
import src.service.SaleService.PaymentMethod;
import src.ui.Dialogs;
import src.ui.Theme;
import src.ui.Ui;
import src.util.Dates;
import src.util.Money;

import java.awt.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Read-only view of one sale: what was bought, how it was paid and what was returned. */
final class SaleDetailDialog {

    private SaleDetailDialog() {
    }

    static void show(Component parent, int saleId) {

        SaleDAO dao = new SaleDAO();

        Sale sale = Dialogs.query(parent, () -> dao.findById(saleId), null);

        if (sale == null) {
            return;
        }

        List<SaleReturn> returns = Dialogs.query(parent, () -> dao.returnsForSale(saleId),
                new ArrayList<SaleReturn>());

        Window owner = SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, "Sale " + sale.getReceiptNo(), Dialog.ModalityType.APPLICATION_MODAL);

        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Theme.card());
        root.setBorder(new EmptyBorder(20, 22, 18, 22));

        // ---- summary ----
        JPanel summary = Ui.panel(new GridLayout(0, 4, 20, 10));
        summary.add(fact("RECEIPT", sale.getReceiptNo()));
        summary.add(fact("DATE", Dates.format(sale.getSaleDate())));
        summary.add(fact("CASHIER", sale.getCashierName()));
        summary.add(fact("STATUS", sale.getStatusLabel()));
        summary.add(fact("PAYMENT", PaymentMethod.fromDb(sale.getPaymentMethod()).label
                + (sale.getPaymentReference() != null ? " (" + sale.getPaymentReference() + ")" : "")));
        summary.add(fact("SUBTOTAL", Money.format(sale.getSubtotal())));
        summary.add(fact("DISCOUNT", sale.getDiscountAmount().signum() == 0 ? "None"
                : Money.format(sale.getDiscountAmount())
                + ("PERCENT".equals(sale.getDiscountType()) ? " (" + sale.getDiscountValue().stripTrailingZeros().toPlainString() + "%)" : "")));
        summary.add(fact("TOTAL", Money.format(sale.getTotal())));

        // ---- items ----
        Ui.DataTable items = new Ui.DataTable(
                new String[]{"Product", "Qty", "Unit price", "Discount", "Line total", "Returned"},
                new int[]{SwingConstants.LEFT, SwingConstants.CENTER, SwingConstants.RIGHT,
                        SwingConstants.RIGHT, SwingConstants.RIGHT, SwingConstants.CENTER});
        items.setWidths(220, 50, 100, 90, 100, 70);

        List<Object[]> rows = new ArrayList<>();
        for (SaleItem i : sale.getItems()) {
            rows.add(new Object[]{i.getProductName() + (i.getUnit() == null ? "" : " (" + i.getUnit() + ")"),
                    i.getQuantity(), i.getUnitPrice(), i.getLineDiscount(), i.getLineTotal(), i.getReturnedQty()});
        }
        items.setRows(rows);

        JScrollPane itemScroll = Ui.tableScroll(items);
        itemScroll.setPreferredSize(new Dimension(640, Math.min(220, 40 + 34 * Math.max(2, rows.size()))));

        JPanel center = Ui.column();
        summary.setAlignmentX(Component.LEFT_ALIGNMENT);
        itemScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        center.add(summary);
        center.add(Box.createVerticalStrut(14));
        center.add(itemScroll);

        // ---- returns ----
        if (!returns.isEmpty()) {

            center.add(Box.createVerticalStrut(14));
            center.add(Ui.label("Returns and refunds", Font.BOLD, 13, Theme.text()));
            center.add(Box.createVerticalStrut(6));

            BigDecimal refunded = BigDecimal.ZERO;

            for (SaleReturn r : returns) {

                StringBuilder what = new StringBuilder();
                for (SaleReturn.Item i : r.getItems()) {
                    what.append(what.length() > 0 ? ", " : "").append(i.getQuantity()).append(" x ").append(i.getProductName());
                }

                JLabel l = Ui.label(r.getReturnNo() + "  ·  " + Dates.format(r.getReturnDate()) + "  ·  "
                        + Money.format(r.getRefundTotal()) + "  ·  " + what, Font.PLAIN, 12, Theme.muted());
                center.add(l);
                center.add(Box.createVerticalStrut(3));

                refunded = refunded.add(r.getRefundTotal());
            }

            center.add(Ui.label("Net after refunds: " + Money.format(sale.getTotal().subtract(refunded)),
                    Font.BOLD, 12, Theme.text()));
        }

        JButton close = Ui.button("Close", Ui.ButtonKind.SECONDARY);
        close.addActionListener(e -> dialog.dispose());

        JPanel bottom = Ui.panel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        bottom.add(close);

        root.add(center, BorderLayout.CENTER);
        root.add(bottom, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.getRootPane().setDefaultButton(close);
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    private static JPanel fact(String caption, String value) {

        JPanel p = Ui.column();
        p.add(Ui.caption(caption, Theme.muted()));
        p.add(Box.createVerticalStrut(3));
        p.add(Ui.label(value == null ? "" : value, Font.PLAIN, 13, Theme.text()));

        return p;
    }
}
