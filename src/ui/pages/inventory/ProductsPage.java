package src.ui.pages.inventory;

import src.ui.pages.Page;

import src.dao.LookupDAO;
import src.dao.LookupDAO.Kind;
import src.dao.ProductDAO;
import src.model.Product;
import src.security.Permission;
import src.security.Session;
import src.service.InventoryService;
import src.service.LookupService;
import src.service.ProductService;
import src.ui.Dialogs;
import src.ui.Theme;
import src.ui.Ui;
import src.util.Money;
import src.util.Validation;

import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;

/**
 * Product management: search, add, update, adjust stock and archive.
 * Products are archived instead of deleted, so old sales and receipts stay complete.
 */
public class ProductsPage extends Page {

    private enum View {
        ACTIVE("Active"), ARCHIVED("Archived");

        final String label;

        View(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** A choice in a dropdown: shows the name, remembers the id. */
    private static final class Opt {
        final int id;
        final String name;

        Opt(int id, String name) {
            this.id = id;
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private final ProductDAO productDao = new ProductDAO();
    private final ProductService productService = new ProductService();

    private final boolean canEdit = Session.can(Permission.PRODUCT_EDIT);
    private final boolean canAdjust = Session.can(Permission.STOCK_ADJUST);
    private final boolean canLookup = Session.can(Permission.LOOKUP_MANAGE);

    private View view = View.ACTIVE;
    private final List<Product> products = new ArrayList<>();
    private final Map<Integer, String> categoryNames = new HashMap<>();
    private final Map<Integer, String> brandNames = new HashMap<>();
    private final Map<Integer, String> supplierNames = new HashMap<>();

    private final JTextField txtSearch = new Ui.PlaceholderField("Search by name, category, brand, supplier or unit", 24);
    private final Ui.DataTable table;

    // form
    private final JTextField txtName = new Ui.PlaceholderField("Product name", 14);
    private final JComboBox<Opt> cmbCategory = new JComboBox<>();
    private final JComboBox<Opt> cmbBrand = new JComboBox<>();
    private final JComboBox<Opt> cmbSupplier = new JComboBox<>();
    private final JTextField txtUnit = new Ui.PlaceholderField("e.g. Piece", 8);
    private final JTextField txtPrice = new Ui.PlaceholderField("0.00", 8);
    private final JTextField txtCost = new Ui.PlaceholderField("Optional", 8);
    private final JTextField txtReorder = new Ui.PlaceholderField("10", 6);
    private final JTextField txtQty = new Ui.PlaceholderField("0", 6);
    private final JTextField lblDate = new JTextField(LocalDate.now().toString());

    private final JButton btnAdd = Ui.button("+  Add product", Ui.ButtonKind.PRIMARY);
    private final JButton btnUpdate = Ui.button("Update", Ui.ButtonKind.PRIMARY);
    private final JButton btnAdjust = Ui.button("Adjust stock", Ui.ButtonKind.SECONDARY);
    private final JButton btnArchive = Ui.button("Archive", Ui.ButtonKind.SECONDARY);
    private final JButton btnRestore = Ui.button("Restore", Ui.ButtonKind.PRIMARY);
    private final JButton btnClear = Ui.button("Clear form", Ui.ButtonKind.SECONDARY);

    private Product selected;

    public ProductsPage(Nav nav) {

        super(nav, "Products", "Manage your products, prices and stock levels.");

        String[] cols = canEdit
                ? new String[]{"ID", "Product", "Category", "Brand", "Supplier", "Unit", "Price", "Cost", "Stock", "Added"}
                : new String[]{"ID", "Product", "Category", "Brand", "Supplier", "Unit", "Price", "Stock", "Added"};

        int[] aligns = canEdit
                ? new int[]{SwingConstants.CENTER, SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.LEFT,
                SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.RIGHT, SwingConstants.RIGHT,
                SwingConstants.LEFT, SwingConstants.LEFT}
                : new int[]{SwingConstants.CENTER, SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.LEFT,
                SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.RIGHT, SwingConstants.LEFT,
                SwingConstants.LEFT};

        table = new Ui.DataTable(cols, aligns);
        table.hideColumn(0);
        table.setEmptyMessage("No products found.");

        // Give the product name room (widths are for the visible columns)
        if (canEdit) {
            table.setWidths(190, 110, 90, 130, 70, 110, 100, 125, 100);
        } else {
            table.setWidths(190, 110, 90, 130, 70, 110, 125, 100);
        }

        if (canEdit) {
            addAction(new Ui.Segmented<>(View.values(), View.ACTIVE, 90, v -> {
                view = v;
                selected = null;
                clearForm();
                load();
            }));
        }

        // ---- list card ----
        JButton search = Ui.button("Search", Ui.ButtonKind.PRIMARY);
        JButton showAll = Ui.button("Show all", Ui.ButtonKind.SECONDARY);

        Ui.Card listCard = card(new BorderLayout(0, 12), 14);
        listCard.add(Ui.row(8, txtSearch, search, showAll), BorderLayout.NORTH);
        listCard.add(Ui.tableScroll(table), BorderLayout.CENTER);

        JPanel body = Ui.panel(new BorderLayout(0, 14));
        body.add(listCard, BorderLayout.CENTER);

        if (canEdit) {
            body.add(buildForm(), BorderLayout.SOUTH);
        }

        setBody(body);

        search.addActionListener(e -> load());
        txtSearch.addActionListener(e -> load());
        showAll.addActionListener(e -> {
            txtSearch.setText("");
            load();
        });

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                pick();
            }
        });

        updateButtons();
    }

    // -----------------------------------------------------
    // FORM
    // -----------------------------------------------------

    private JComponent buildForm() {

        Ui.styleCombo(cmbCategory);
        Ui.styleCombo(cmbBrand);
        Ui.styleCombo(cmbSupplier);

        lblDate.setFont(Theme.font(Font.PLAIN, 13));
        lblDate.setForeground(Theme.muted());
        lblDate.setOpaque(true);
        lblDate.setBackground(Theme.control());
        lblDate.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(Theme.border(), 1), new EmptyBorder(8, 10, 8, 10)));

        JPanel grid = Ui.panel(new GridLayout(2, 5, 12, 10));
        grid.add(Ui.field("PRODUCT NAME", txtName));
        grid.add(Ui.field("CATEGORY", withPlus(cmbCategory, Kind.CATEGORY)));
        grid.add(Ui.field("BRAND", withPlus(cmbBrand, Kind.BRAND)));
        grid.add(Ui.field("SUPPLIER", withPlus(cmbSupplier, Kind.SUPPLIER)));
        grid.add(Ui.field("UNIT", txtUnit));
        grid.add(Ui.field("PRICE (PHP)", txtPrice));
        grid.add(Ui.field("COST PRICE (OPTIONAL)", txtCost));
        grid.add(Ui.field("REORDER LEVEL", txtReorder));
        grid.add(Ui.field("QUANTITY", txtQty));
        Ui.styleField(lblDate);
        lblDate.setEditable(false);
        lblDate.setFocusable(false);
        lblDate.setPreferredSize(new Dimension(100, 36));
        grid.add(Ui.field("DATE ADDED", lblDate));

        JPanel buttons = Ui.row(8, btnClear, btnAdjust, btnArchive, btnRestore, btnUpdate, btnAdd);
        btnAdjust.setVisible(canAdjust);

        Ui.Card form = card(new BorderLayout(0, 12), 14);
        form.add(Ui.toolbar(Ui.label("Product information", Font.BOLD, 15, Theme.text()), buttons), BorderLayout.NORTH);
        form.add(grid, BorderLayout.CENTER);

        btnAdd.addActionListener(e -> add());
        btnUpdate.addActionListener(e -> update());
        btnClear.addActionListener(e -> {
            table.clearSelection();
            selected = null;
            clearForm();
        });
        btnAdjust.addActionListener(e -> {
            if (selected != null && StockAdjustDialog.show(this, selected.getId(), selected.getName(),
                    selected.getQuantity(), InventoryService.Mode.STOCK_IN)) {
                reselectAfter(selected.getId());
            }
        });
        btnArchive.addActionListener(e -> archive(true));
        btnRestore.addActionListener(e -> archive(false));

        return form;
    }

    /** A dropdown with a small "+" button to add a new entry without leaving the form. */
    private JComponent withPlus(JComboBox<Opt> combo, Kind kind) {

        JPanel p = Ui.panel(new BorderLayout(6, 0));
        p.add(combo, BorderLayout.CENTER);

        if (canLookup) {

            JButton plus = Ui.button("+", Ui.ButtonKind.SECONDARY);
            plus.setToolTipText("Add " + kind.label.toLowerCase());
            plus.setPreferredSize(new Dimension(38, 36));
            plus.setBorder(new EmptyBorder(6, 10, 6, 10));
            plus.addActionListener(e -> {
                int id = LookupEditDialog.show(this, kind, null);
                if (id > 0) {
                    loadLookups();
                    for (int i = 0; i < combo.getItemCount(); i++) {
                        if (combo.getItemAt(i).id == id) combo.setSelectedIndex(i);
                    }
                }
            });
            p.add(plus, BorderLayout.EAST);
        }

        combo.setPreferredSize(new Dimension(120, 36));

        return p;
    }

    private void updateButtons() {

        boolean archivedView = view == View.ARCHIVED;
        boolean has = selected != null;

        btnAdd.setVisible(!archivedView);
        btnUpdate.setVisible(!archivedView);
        btnAdjust.setVisible(canAdjust && !archivedView);
        btnArchive.setVisible(!archivedView);
        btnRestore.setVisible(archivedView);

        btnUpdate.setEnabled(has);
        btnAdjust.setEnabled(has);
        btnArchive.setEnabled(has);
        btnRestore.setEnabled(has);

        for (JComponent c : new JComponent[]{txtName, cmbCategory, cmbBrand, cmbSupplier, txtUnit, txtPrice,
                txtCost, txtReorder, txtQty}) {
            c.setEnabled(!archivedView);
        }
    }

    private void clearForm() {

        txtName.setText("");
        txtUnit.setText("");
        txtPrice.setText("");
        txtCost.setText("");
        txtReorder.setText("10");
        txtQty.setText("");
        lblDate.setText(LocalDate.now().toString());

        if (cmbCategory.getItemCount() > 0) cmbCategory.setSelectedIndex(0);
        if (cmbBrand.getItemCount() > 0) cmbBrand.setSelectedIndex(0);
        if (cmbSupplier.getItemCount() > 0) cmbSupplier.setSelectedIndex(0);

        updateButtons();
    }

    private void pick() {

        Object id = table.selectedValue(0);

        selected = null;

        if (id != null) {
            for (Product p : products) {
                if (p.getId() == (Integer) id) selected = p;
            }
        }

        if (selected != null && canEdit) {

            txtName.setText(selected.getName());
            txtUnit.setText(selected.getUnit());
            txtPrice.setText(Money.plain(Money.of(selected.getPrice())));
            txtCost.setText(selected.getCostPrice() == null ? "" : Money.plain(Money.of(selected.getCostPrice())));
            txtReorder.setText(String.valueOf(selected.getReorderLevel()));
            txtQty.setText(String.valueOf(selected.getQuantity()));
            lblDate.setText(String.valueOf(selected.getDateAdded()));

            choose(cmbCategory, selected.getCategoryId());
            choose(cmbBrand, selected.getBrandId());
            choose(cmbSupplier, selected.getSupplierId());
        }

        updateButtons();
    }

    private static void choose(JComboBox<Opt> combo, int id) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (combo.getItemAt(i).id == id) {
                combo.setSelectedIndex(i);
                return;
            }
        }
    }

    // -----------------------------------------------------
    // ACTIONS
    // -----------------------------------------------------

    /** Reads the form. Returns null (after telling the user) when something is wrong. */
    private Product readForm() {

        String error = Validation.text(txtName.getText(), "Product name", ProductService.MAX_NAME, true);
        if (error == null) error = Validation.text(txtUnit.getText(), "Unit", ProductService.MAX_UNIT, true);

        if (error != null) {
            Dialogs.warn(this, error);
            return null;
        }

        if (cmbCategory.getSelectedItem() == null || cmbBrand.getSelectedItem() == null
                || cmbSupplier.getSelectedItem() == null) {
            Dialogs.warn(this, "Please choose a category, brand and supplier (use the + button to add one).");
            return null;
        }

        BigDecimal price = Money.parse(txtPrice.getText());
        if (price == null || price.signum() <= 0) {
            Dialogs.warn(this, "Enter a valid price greater than 0 (up to 2 decimals).");
            return null;
        }

        BigDecimal cost = null;
        if (!txtCost.getText().trim().isEmpty()) {
            cost = Money.parse(txtCost.getText());
            if (cost == null) {
                Dialogs.warn(this, "Enter a valid cost price, or leave it empty if unknown.");
                return null;
            }
        }

        Integer qty = Validation.parseInt(txtQty.getText().trim().isEmpty() ? "0" : txtQty.getText(),
                0, ProductService.MAX_QUANTITY);
        if (qty == null) {
            Dialogs.warn(this, "Quantity must be a whole number from 0 to " + ProductService.MAX_QUANTITY + ".");
            return null;
        }

        Integer reorder = Validation.parseInt(txtReorder.getText().trim().isEmpty() ? "10" : txtReorder.getText(),
                0, ProductService.MAX_QUANTITY);
        if (reorder == null) {
            Dialogs.warn(this, "Reorder level must be a whole number, 0 or more.");
            return null;
        }

        Product p = new Product();
        p.setName(txtName.getText().trim());
        p.setCategoryId(((Opt) cmbCategory.getSelectedItem()).id);
        p.setBrandId(((Opt) cmbBrand.getSelectedItem()).id);
        p.setSupplierId(((Opt) cmbSupplier.getSelectedItem()).id);
        p.setUnit(txtUnit.getText().trim());
        p.setPrice(price.doubleValue());
        p.setCostPrice(cost == null ? null : cost.doubleValue());
        p.setQuantity(qty);
        p.setReorderLevel(reorder);
        p.setDateAdded(LocalDate.now());

        return p;
    }

    private void add() {

        Product p = readForm();

        if (p == null) return;

        final int[] id = {0};

        if (Dialogs.guard(this, () -> id[0] = productService.addProduct(p))) {
            clearForm();
            table.clearSelection();
            load();
            setStatus("Added \"" + p.getName() + "\".");
        }
    }

    private void update() {

        if (selected == null) {
            Dialogs.warn(this, "Select a product from the list first.");
            return;
        }

        Product p = readForm();

        if (p == null) return;

        p.setId(selected.getId());
        p.setDateAdded(selected.getDateAdded());

        if (Dialogs.guard(this, () -> productService.updateProduct(p))) {
            reselectAfter(p.getId());
            setStatus("Updated \"" + p.getName() + "\".");
        }
    }

    private void archive(boolean archive) {

        if (selected == null) {
            Dialogs.warn(this, "Select a product from the list first.");
            return;
        }

        Product p = selected;

        String message = archive
                ? "Archive \"" + p.getName() + "\"?\n\nIt will no longer appear in sales or product lists. "
                + "Past sales, receipts and stock history are kept, and you can restore it later."
                : "Restore \"" + p.getName() + "\" so it can be sold again?";

        if (!Dialogs.confirm(this, archive ? "Archive product?" : "Restore product?", message,
                archive ? "Archive" : "Restore")) {
            return;
        }

        if (Dialogs.guard(this, () -> {
            if (archive) productService.archiveProduct(p.getId());
            else productService.restoreProduct(p.getId());
        })) {
            selected = null;
            clearForm();
            load();
            setStatus((archive ? "Archived \"" : "Restored \"") + p.getName() + "\".");
        }
    }

    private void reselectAfter(int productId) {

        load();

        for (int r = 0; r < table.getRowCount(); r++) {
            if ((Integer) table.valueAt(r, 0) == productId) {
                table.setRowSelectionInterval(r, r);
                return;
            }
        }
    }

    // -----------------------------------------------------
    // DATA
    // -----------------------------------------------------

    @Override
    public void onShow() {
        loadLookups();
        load();
    }

    private void loadLookups() {

        fill(Kind.CATEGORY, categoryNames, cmbCategory);
        fill(Kind.BRAND, brandNames, cmbBrand);
        fill(Kind.SUPPLIER, supplierNames, cmbSupplier);
    }

    private void fill(Kind kind, Map<Integer, String> names, JComboBox<Opt> combo) {

        Object previous = combo.getSelectedItem();

        names.clear();
        combo.removeAllItems();

        for (LookupDAO.Row r : Dialogs.query(this, new LookupService(kind)::list, new ArrayList<LookupDAO.Row>())) {
            names.put(r.id, r.name);
            combo.addItem(new Opt(r.id, r.name));
        }

        if (previous instanceof Opt) {
            choose(combo, ((Opt) previous).id);
        }
    }

    private void load() {

        boolean archived = view == View.ARCHIVED;
        String keyword = txtSearch.getText().trim();

        products.clear();
        products.addAll(keyword.isEmpty()
                ? productDao.getProducts(archived)
                : productDao.searchProducts(keyword, archived));

        List<Object[]> rows = new ArrayList<>();
        long units = 0;
        BigDecimal value = BigDecimal.ZERO;

        for (Product p : products) {

            Ui.Status stock = p.getQuantity() <= 0
                    ? new Ui.Status("Out of stock", Ui.Level.BAD)
                    : p.isLowStock()
                    ? new Ui.Status(p.getQuantity() + " (low)", Ui.Level.WARN)
                    : new Ui.Status(String.valueOf(p.getQuantity()), Ui.Level.OK);

            BigDecimal price = Money.of(p.getPrice());

            if (canEdit) {
                rows.add(new Object[]{p.getId(), p.getName(), categoryNames.getOrDefault(p.getCategoryId(), ""),
                        brandNames.getOrDefault(p.getBrandId(), ""), supplierNames.getOrDefault(p.getSupplierId(), ""),
                        p.getUnit(), price, p.getCostPrice() == null ? null : Money.of(p.getCostPrice()),
                        stock, p.getDateAdded()});
            } else {
                rows.add(new Object[]{p.getId(), p.getName(), categoryNames.getOrDefault(p.getCategoryId(), ""),
                        brandNames.getOrDefault(p.getBrandId(), ""), supplierNames.getOrDefault(p.getSupplierId(), ""),
                        p.getUnit(), price, stock, p.getDateAdded()});
            }

            units += p.getQuantity();
            value = value.add(price.multiply(BigDecimal.valueOf(p.getQuantity())));
        }

        table.setRows(rows);
        table.setEmptyMessage(archived ? "No archived products." : "No products found.");

        selected = null;
        updateButtons();

        setStatus(products.size() + (archived ? " archived" : "") + (products.size() == 1 ? " product" : " products")
                + "  ·  " + String.format("%,d", units) + " units  ·  Stock value " + Money.format(value));
    }
}
