package src.ui.pages.sales;

import src.ui.pages.Page;

import src.dao.ProductDAO;
import src.model.CartItem;
import src.model.Product;
import src.security.Permission;
import src.security.Session;
import src.service.BusinessException;
import src.service.SaleService;
import src.service.SaleService.DiscountType;
import src.service.SaleService.PaymentMethod;
import src.ui.Dialogs;
import src.ui.Theme;
import src.ui.Ui;
import src.util.Money;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Point of sale: pick products, adjust quantities, apply a discount, take payment. */
public class NewSalePage extends Page {

    private final ProductDAO productDao = new ProductDAO();
    private final SaleService saleService = new SaleService();

    private final List<CartItem> cart = new ArrayList<>();
    private final List<Product> catalog = new ArrayList<>();

    // product picker
    private final JTextField txtSearch = new Ui.PlaceholderField("Search products by name…", 18);
    private final Ui.DataTable productTable = new Ui.DataTable(
            new String[]{"ID", "Product", "Unit", "Price", "Stock"},
            new int[]{SwingConstants.CENTER, SwingConstants.LEFT, SwingConstants.LEFT,
                    SwingConstants.RIGHT, SwingConstants.LEFT});

    // cart
    private final Ui.DataTable cartTable = new Ui.DataTable(
            new String[]{"ID", "Item", "Qty", "Price", "Subtotal"},
            new int[]{SwingConstants.CENTER, SwingConstants.LEFT, SwingConstants.CENTER,
                    SwingConstants.RIGHT, SwingConstants.RIGHT});
    private final JSpinner spnQty = new Ui.QuantitySpinner(new SpinnerNumberModel(1, 1, 1, 1));
    private boolean updatingSpinner = false;

    // totals and payment
    private final JComboBox<DiscountType> cmbDiscount = Ui.combo(DiscountType.values());
    private final JTextField txtDiscount = new Ui.PlaceholderField("Value", 6);
    private final JComboBox<PaymentMethod> cmbPayment = Ui.combo(PaymentMethod.values());
    private final JTextField txtPayment = new Ui.PlaceholderField("0.00", 10);
    private final JLabel lblPaymentCaption = Ui.caption("AMOUNT RECEIVED", Theme.muted());
    private final JLabel lblSubtotal = valueLabel(13, Font.PLAIN);
    private final JLabel lblDiscountAmount = valueLabel(13, Font.PLAIN);
    private final JLabel lblTotal = valueLabel(22, Font.BOLD);
    private final JLabel lblChange = valueLabel(13, Font.BOLD);
    private final JButton btnComplete = Ui.button("Complete sale", Ui.ButtonKind.PRIMARY);
    private final JButton btnRemove = Ui.button("Remove", Ui.ButtonKind.SECONDARY);
    private final JButton btnClear = Ui.button("Clear cart", Ui.ButtonKind.SECONDARY);

    public NewSalePage(Nav nav) {

        super(nav, "New Sale", "Pick products, review the cart and take payment.");

        productTable.hideColumn(0);
        cartTable.hideColumn(0);
        productTable.setEmptyMessage("No products to sell.");
        cartTable.setEmptyMessage("The cart is empty. Add a product from the list.");
        productTable.setWidths(240, 70, 100, 110);
        cartTable.setWidths(180, 50, 90, 100);

        JPanel body = Ui.panel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;

        c.gridx = 0;
        c.weightx = 0.56;
        c.insets = new Insets(0, 0, 0, 7);
        body.add(buildPicker(), c);

        c.gridx = 1;
        c.weightx = 0.44;
        c.insets = new Insets(0, 7, 0, 0);
        body.add(buildCart(), c);

        setBody(body);
        wire();
        recalc();
    }

    private static JLabel valueLabel(float size, int style) {
        JLabel l = new JLabel("₱0.00", SwingConstants.RIGHT);
        l.setFont(Theme.font(style, size));
        l.setForeground(Theme.text());
        return l;
    }

    // -----------------------------------------------------
    // LEFT: PRODUCT PICKER
    // -----------------------------------------------------

    private JComponent buildPicker() {

        Ui.Card card = card(new BorderLayout(0, 10), 14);

        JButton add = Ui.button("Add to cart", Ui.ButtonKind.PRIMARY);
        add.addActionListener(e -> addSelected());

        JPanel top = Ui.panel(new BorderLayout(10, 0));
        top.add(Ui.label("Products", Font.BOLD, 15, Theme.text()), BorderLayout.WEST);
        txtSearch.setPreferredSize(new Dimension(220, 36));
        top.add(txtSearch, BorderLayout.CENTER);
        top.add(add, BorderLayout.EAST);

        card.add(top, BorderLayout.NORTH);
        card.add(Ui.tableScroll(productTable), BorderLayout.CENTER);
        card.add(Ui.label("Double-click a product or press Enter in the search box to add it.",
                Font.PLAIN, 11, Theme.muted()), BorderLayout.SOUTH);

        return card;
    }

    // -----------------------------------------------------
    // RIGHT: CART + PAYMENT
    // -----------------------------------------------------

    private JComponent buildCart() {

        Ui.Card card = card(new BorderLayout(0, 10), 14);

        JPanel top = Ui.panel(new BorderLayout());
        top.add(Ui.label("Current sale", Font.BOLD, 15, Theme.text()), BorderLayout.WEST);
        top.add(btnClear, BorderLayout.EAST);

        // quantity row for the selected line
        spnQty.setPreferredSize(new Dimension(84, 34));
        spnQty.setFont(Theme.font(Font.PLAIN, 13));

        JPanel qtyRow = Ui.panel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        qtyRow.add(Ui.label("Quantity of selected item", Font.PLAIN, 12, Theme.muted()));
        qtyRow.add(spnQty);
        qtyRow.add(btnRemove);

        JScrollPane cartScroll = Ui.tableScroll(cartTable);
        cartScroll.setPreferredSize(new Dimension(300, 150));

        JPanel middle = Ui.panel(new BorderLayout(0, 8));
        middle.add(cartScroll, BorderLayout.CENTER);
        middle.add(qtyRow, BorderLayout.SOUTH);

        card.add(top, BorderLayout.NORTH);
        card.add(middle, BorderLayout.CENTER);
        card.add(buildCheckout(), BorderLayout.SOUTH);

        return card;
    }

    private JComponent buildCheckout() {

        JPanel box = Ui.column();

        // discount + payment inputs
        JPanel inputs = Ui.panel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1;
        g.insets = new Insets(0, 0, 8, 8);

        boolean canDiscount = Session.can(Permission.SALE_DISCOUNT);

        g.gridx = 0;
        g.gridy = 0;
        if (canDiscount) {
            inputs.add(Ui.field("DISCOUNT", cmbDiscount), g);
            g.gridx = 1;
            g.insets = new Insets(0, 0, 8, 0);
            inputs.add(Ui.field("DISCOUNT VALUE", txtDiscount), g);
        }

        g.gridy = 1;
        g.gridx = 0;
        g.insets = new Insets(0, 0, 0, 8);
        inputs.add(Ui.field("PAYMENT METHOD", cmbPayment), g);

        g.gridx = 1;
        g.insets = new Insets(0, 0, 0, 0);
        JPanel pay = Ui.column();
        pay.add(lblPaymentCaption);
        pay.add(Box.createVerticalStrut(5));
        txtPayment.setAlignmentX(Component.LEFT_ALIGNMENT);
        txtPayment.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        txtPayment.setPreferredSize(new Dimension(100, 38));
        pay.add(txtPayment);
        inputs.add(pay, g);

        // totals
        JPanel totals = Ui.panel(new GridLayout(0, 2, 8, 4));
        totals.add(Ui.label("Subtotal", Font.PLAIN, 13, Theme.muted()));
        totals.add(lblSubtotal);
        if (canDiscount) {
            totals.add(Ui.label("Discount", Font.PLAIN, 13, Theme.muted()));
            totals.add(lblDiscountAmount);
        }
        totals.add(Ui.label("Total", Font.BOLD, 15, Theme.text()));
        totals.add(lblTotal);
        totals.add(Ui.label("Change", Font.PLAIN, 13, Theme.muted()));
        totals.add(lblChange);

        btnComplete.setFont(Theme.font(Font.BOLD, 14));
        btnComplete.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnComplete.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        btnComplete.setPreferredSize(new Dimension(100, 44));

        inputs.setAlignmentX(Component.LEFT_ALIGNMENT);
        totals.setAlignmentX(Component.LEFT_ALIGNMENT);

        box.add(inputs);
        box.add(Box.createVerticalStrut(12));
        box.add(totals);
        box.add(Box.createVerticalStrut(12));
        box.add(btnComplete);

        return box;
    }

    // -----------------------------------------------------
    // EVENTS
    // -----------------------------------------------------

    private void wire() {

        DocumentListener refresh = new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { recalc(); }
            public void removeUpdate(DocumentEvent e) { recalc(); }
            public void changedUpdate(DocumentEvent e) { recalc(); }
        };

        txtDiscount.getDocument().addDocumentListener(refresh);
        txtPayment.getDocument().addDocumentListener(refresh);

        txtSearch.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { productTable.filterText(txtSearch.getText()); }
            public void removeUpdate(DocumentEvent e) { productTable.filterText(txtSearch.getText()); }
            public void changedUpdate(DocumentEvent e) { productTable.filterText(txtSearch.getText()); }
        });

        txtSearch.addActionListener(e -> {
            if (productTable.getRowCount() > 0) {
                productTable.setRowSelectionInterval(0, 0);
                addSelected();
            }
        });

        productTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    addSelected();
                }
            }
        });

        cmbDiscount.addActionListener(e -> {
            txtDiscount.setEnabled(cmbDiscount.getSelectedItem() != DiscountType.NONE);
            if (!txtDiscount.isEnabled()) {
                txtDiscount.setText("");
            }
            recalc();
        });
        txtDiscount.setEnabled(false);

        cmbPayment.addActionListener(e -> {
            boolean cash = cmbPayment.getSelectedItem() == PaymentMethod.CASH;
            lblPaymentCaption.setText(cash ? "AMOUNT RECEIVED" : "REFERENCE NO. (OPTIONAL)");
            txtPayment.setText("");
            recalc();
        });

        cartTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                syncSpinner();
            }
        });

        spnQty.addChangeListener(e -> {
            if (!updatingSpinner) {
                CartItem item = selectedItem();
                if (item != null) {
                    item.setQuantity((Integer) spnQty.getValue());
                    refreshCart(item.getProductId());
                }
            }
        });

        btnRemove.addActionListener(e -> {
            CartItem item = selectedItem();
            if (item != null) {
                cart.remove(item);
                refreshCart(-1);
            }
        });

        btnClear.addActionListener(e -> {
            if (!cart.isEmpty() && Dialogs.confirm(this, "Clear the cart?",
                    "Remove all items from the current sale?", "Clear cart")) {
                cart.clear();
                refreshCart(-1);
            }
        });

        btnComplete.addActionListener(e -> complete());
    }

    // -----------------------------------------------------
    // CART LOGIC
    // -----------------------------------------------------

    private Product selectedProduct() {

        Object id = productTable.selectedValue(0);

        if (id == null) return null;

        for (Product p : catalog) {
            if (p.getId() == (Integer) id) return p;
        }

        return null;
    }

    private CartItem selectedItem() {

        Object id = cartTable.selectedValue(0);

        if (id == null) return null;

        for (CartItem c : cart) {
            if (c.getProductId() == (Integer) id) return c;
        }

        return null;
    }

    private void addSelected() {

        Product p = selectedProduct();

        if (p == null) {
            Dialogs.warn(this, "Select a product from the list first.");
            return;
        }

        if (p.getQuantity() <= 0) {
            Dialogs.warn(this, p.getName() + " is out of stock.");
            return;
        }

        for (CartItem c : cart) {
            if (c.getProductId() == p.getId()) {
                if (c.getQuantity() >= p.getQuantity()) {
                    Dialogs.warn(this, "Only " + p.getQuantity() + " of " + p.getName() + " in stock.");
                    return;
                }
                c.setQuantity(c.getQuantity() + 1);
                refreshCart(p.getId());
                return;
            }
        }

        cart.add(new CartItem(p.getId(), p.getName(), p.getUnit(), Money.of(p.getPrice()),
                p.getQuantity(), 1));

        refreshCart(p.getId());
    }

    private void refreshCart(int selectProductId) {

        List<Object[]> rows = new ArrayList<>();

        for (CartItem c : cart) {
            rows.add(new Object[]{c.getProductId(), c.getName(), c.getQuantity(),
                    c.getUnitPrice(), c.getSubtotal()});
        }

        cartTable.setRows(rows);

        for (int r = 0; r < cartTable.getRowCount(); r++) {
            if ((Integer) cartTable.valueAt(r, 0) == selectProductId) {
                cartTable.setRowSelectionInterval(r, r);
            }
        }

        syncSpinner();
        recalc();
    }

    private void syncSpinner() {

        CartItem item = selectedItem();

        updatingSpinner = true;

        if (item == null) {
            spnQty.setModel(new SpinnerNumberModel(1, 1, 1, 1));
            spnQty.setEnabled(false);
            btnRemove.setEnabled(false);
        } else {
            spnQty.setModel(new SpinnerNumberModel(item.getQuantity(), 1, item.getAvailable(), 1));
            spnQty.setEnabled(true);
            btnRemove.setEnabled(true);
        }

        updatingSpinner = false;
    }

    // -----------------------------------------------------
    // TOTALS
    // -----------------------------------------------------

    private DiscountType discountType() {
        return Session.can(Permission.SALE_DISCOUNT)
                ? (DiscountType) cmbDiscount.getSelectedItem()
                : DiscountType.NONE;
    }

    private BigDecimal discountValue() {
        return discountType() == DiscountType.NONE ? null : Money.parse(txtDiscount.getText());
    }

    private boolean isCash() {
        return cmbPayment.getSelectedItem() == PaymentMethod.CASH;
    }

    private void recalc() {

        btnComplete.setEnabled(!cart.isEmpty());
        btnClear.setEnabled(!cart.isEmpty());

        SaleService.Totals t;

        try {
            t = SaleService.computeTotals(cart, discountType(), discountValue());
            setStatus(cart.isEmpty() ? "Add a product to start a sale." : cart.size() + " item(s) in the cart.");
        } catch (BusinessException e) {
            t = SaleService.computeTotals(cart, DiscountType.NONE, null);
            setStatus(e.getMessage());
        }

        lblSubtotal.setText(Money.format(t.subtotal));
        lblDiscountAmount.setText("-" + Money.format(t.discount));
        lblTotal.setText(Money.format(t.total));

        if (isCash()) {
            BigDecimal paid = Money.parse(txtPayment.getText());
            lblChange.setText(paid == null || paid.compareTo(t.total) < 0
                    ? "-" : Money.format(paid.subtract(t.total)));
        } else {
            lblChange.setText("-");
        }
    }

    // -----------------------------------------------------
    // COMPLETE
    // -----------------------------------------------------

    private void complete() {

        PaymentMethod method = (PaymentMethod) cmbPayment.getSelectedItem();
        DiscountType dType = discountType();

        BigDecimal dValue = discountValue();
        if (dType != DiscountType.NONE && dValue == null) {
            Dialogs.warn(this, "Enter a valid discount value.");
            return;
        }

        BigDecimal tendered = null;
        String reference = null;

        if (isCash()) {
            tendered = Money.parse(txtPayment.getText());
            if (tendered == null) {
                Dialogs.warn(this, "Enter the cash amount received.");
                return;
            }
        } else {
            reference = txtPayment.getText();
        }

        SaleService.Totals totals;
        try {
            totals = SaleService.computeTotals(cart, dType, dValue);
        } catch (BusinessException e) {
            Dialogs.warn(this, e.getMessage());
            return;
        }

        if (!Dialogs.confirm(this, "Complete this sale?",
                "Total to pay: " + Money.format(totals.total) + "\nPayment: " + method.label,
                "Complete sale")) {
            return;
        }

        final BigDecimal fTendered = tendered;
        final String fReference = reference;
        final SaleService.Result[] result = new SaleService.Result[1];

        boolean ok = Dialogs.guard(this, () -> result[0] = saleService.completeSale(
                new ArrayList<>(cart), dType, dValue, method, fReference, fTendered));

        // stock may have changed even when the sale was refused
        loadProducts();

        if (!ok || result[0] == null) {
            return;
        }

        String message = "Receipt " + result[0].sale.getReceiptNo() + "\nTotal " + Money.format(result[0].sale.getTotal())
                + (isCash() ? "\nChange " + Money.format(result[0].sale.getChangeAmount()) : "");

        for (String warning : result[0].stockWarnings) {
            message += "\n\n" + warning;
        }

        cart.clear();
        txtPayment.setText("");
        txtDiscount.setText("");
        cmbDiscount.setSelectedItem(DiscountType.NONE);
        refreshCart(-1);

        Object[] options = {"View receipt", "New sale"};
        int choice = JOptionPane.showOptionDialog(this, message, "Sale completed",
                JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE, null, options, options[1]);

        if (choice == 0) {
            nav.go("receipts", result[0].sale.getId());
        }
    }

    // -----------------------------------------------------
    // DATA
    // -----------------------------------------------------

    @Override
    public void onShow() {
        loadProducts();
        refreshCartStock();
        txtSearch.requestFocusInWindow();
    }

    /** Keep the cart honest if stock or prices changed while the page was closed. */
    private void refreshCartStock() {

        boolean changed = false;

        for (CartItem item : new ArrayList<>(cart)) {

            Product p = null;
            for (Product candidate : catalog) {
                if (candidate.getId() == item.getProductId()) p = candidate;
            }

            if (p == null || p.getQuantity() <= 0 || Money.of(p.getPrice()).compareTo(item.getUnitPrice()) != 0) {
                cart.remove(item);
                changed = true;
            }
        }

        if (changed) {
            Dialogs.warn(this, "Some items were removed from the cart because their price or stock changed.");
            refreshCart(-1);
        }
    }

    private void loadProducts() {

        catalog.clear();
        catalog.addAll(productDao.getAllProducts());

        List<Object[]> rows = new ArrayList<>();

        for (Product p : catalog) {

            Ui.Status stock = p.getQuantity() <= 0
                    ? new Ui.Status("Out of stock", Ui.Level.BAD)
                    : p.isLowStock()
                    ? new Ui.Status(p.getQuantity() + " left", Ui.Level.WARN)
                    : new Ui.Status(p.getQuantity() + " in stock", Ui.Level.OK);

            rows.add(new Object[]{p.getId(), p.getName(), p.getUnit(), Money.of(p.getPrice()), stock});
        }

        productTable.setRows(rows);
        productTable.filterText(txtSearch.getText());
    }
}
