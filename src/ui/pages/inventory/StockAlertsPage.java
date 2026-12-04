package src.ui.pages.inventory;

import src.ui.pages.Page;

import src.dao.LookupDAO.Kind;
import src.dao.LookupDAO;
import src.dao.ProductDAO;
import src.model.Product;
import src.security.Permission;
import src.security.Session;
import src.service.BusinessException;
import src.service.InventoryService;
import src.service.LookupService;
import src.ui.Dialogs;
import src.ui.Theme;
import src.ui.Ui;
import src.util.Validation;

import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;

/** Products that are out of stock or have reached their reorder level. */
public class StockAlertsPage extends Page {

    private enum Filter {
        ALL("All alerts"), OUT("Out of stock"), LOW("Low stock");

        final String label;

        Filter(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final ProductDAO dao = new ProductDAO();
    private final List<Product> alerts = new ArrayList<>();
    private Filter filter = Filter.ALL;

    private final Ui.DataTable table = new Ui.DataTable(
            new String[]{"ID", "Product", "Supplier", "In stock", "Reorder level", "Status"},
            new int[]{SwingConstants.CENTER, SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.CENTER,
                    SwingConstants.CENTER, SwingConstants.LEFT});

    private final JButton btnRestock = Ui.button("Restock", Ui.ButtonKind.PRIMARY);
    private final JButton btnLevel = Ui.button("Change reorder level", Ui.ButtonKind.SECONDARY);

    public StockAlertsPage(Nav nav) {

        super(nav, "Stock Alerts", "Products that need attention before they run out.");

        table.hideColumn(0);
        table.setEmptyMessage("Great news: no products need restocking right now.");
        table.setWidths(240, 150, 90, 110, 130);

        boolean canAdjust = Session.can(Permission.STOCK_ADJUST);
        boolean canEdit = Session.can(Permission.PRODUCT_EDIT);

        btnRestock.setVisible(canAdjust);
        btnLevel.setVisible(canEdit);
        btnRestock.setEnabled(false);
        btnLevel.setEnabled(false);

        addAction(new Ui.Segmented<>(Filter.values(), Filter.ALL, 120, f -> {
            filter = f;
            render();
        }));

        Ui.Card card = card(new BorderLayout(0, 12), 14);
        card.add(Ui.row(8, btnRestock, btnLevel), BorderLayout.NORTH);
        card.add(Ui.tableScroll(table), BorderLayout.CENTER);
        setBody(card);

        table.getSelectionModel().addListSelectionListener(e -> {
            boolean has = table.getSelectedRow() >= 0;
            btnRestock.setEnabled(has);
            btnLevel.setEnabled(has);
        });

        btnRestock.addActionListener(e -> {
            Product p = selected();
            if (p != null && StockAdjustDialog.show(this, p.getId(), p.getName(), p.getQuantity(),
                    InventoryService.Mode.STOCK_IN)) {
                onShow();
                setStatus("Stock updated for " + p.getName() + ".");
            }
        });

        btnLevel.addActionListener(e -> changeLevel());
    }

    private Product selected() {

        Object id = table.selectedValue(0);

        if (id == null) return null;

        for (Product p : alerts) {
            if (p.getId() == (Integer) id) return p;
        }

        return null;
    }

    private void changeLevel() {

        Product p = selected();

        if (p == null) return;

        String input = JOptionPane.showInputDialog(this,
                "Alert me when \"" + p.getName() + "\" reaches this many units or fewer:",
                String.valueOf(p.getReorderLevel()));

        if (input == null) return;

        Integer level = Validation.parseInt(input, 0, 1_000_000);

        if (level == null) {
            Dialogs.warn(this, "Enter a whole number, 0 or more.");
            return;
        }

        if (Dialogs.guard(this, () -> new InventoryService().setReorderLevel(p.getId(), level))) {
            onShow();
        }
    }

    @Override
    public void onShow() {

        alerts.clear();
        alerts.addAll(dao.getStockAlerts());
        render();
    }

    private void render() {

        Map<Integer, String> suppliers = new HashMap<>();
        for (LookupDAO.Row r : Dialogs.query(this, new LookupService(Kind.SUPPLIER)::list,
                new ArrayList<LookupDAO.Row>())) {
            suppliers.put(r.id, r.name);
        }

        List<Object[]> rows = new ArrayList<>();
        int out = 0, low = 0;

        for (Product p : alerts) {

            boolean isOut = p.getQuantity() <= 0;

            if (isOut) out++; else low++;

            if ((filter == Filter.OUT && !isOut) || (filter == Filter.LOW && isOut)) continue;

            rows.add(new Object[]{p.getId(), p.getName(), suppliers.getOrDefault(p.getSupplierId(), ""),
                    p.getQuantity(), p.getReorderLevel(),
                    isOut ? new Ui.Status("Out of stock", Ui.Level.BAD) : new Ui.Status("Low stock", Ui.Level.WARN)});
        }

        table.setRows(rows);
        setStatus(out + " out of stock  ·  " + low + " low stock");
    }
}
