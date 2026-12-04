package src.ui.pages.dashboard;

import src.ui.pages.Page;

import src.dao.DashboardDAO;
import src.dao.DashboardDAO.Period;
import src.dao.SaleDAO;
import src.model.Sale;
import src.ui.Dialogs;
import src.ui.Theme;
import src.ui.Ui;
import src.util.Money;

import java.awt.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;

/** Today at a glance: sales, the sales trend, stock health, best sellers and latest sales. */
public class DashboardPage extends Page {

    private final DashboardDAO dao = new DashboardDAO();
    private final SaleDAO saleDao = new SaleDAO();

    // Sales overview
    private final Ui.Metric revenue = new Ui.Metric("REVENUE TODAY");
    private final Ui.Metric transactions = new Ui.Metric("TRANSACTIONS");
    private final Ui.Metric itemsSold = new Ui.Metric("PRODUCTS SOLD");
    private final Ui.Metric average = new Ui.Metric("AVERAGE SALE");

    // Inventory overview
    private final Ui.Metric totalProducts = new Ui.Metric("TOTAL PRODUCTS");
    private final Ui.Metric availableStock = new Ui.Metric("AVAILABLE STOCK");
    private final Ui.Metric inventoryValue = new Ui.Metric("INVENTORY VALUE");
    private final Ui.Metric lowStock = new Ui.Metric("LOW STOCK");
    private final Ui.Metric outOfStock = new Ui.Metric("OUT OF STOCK");

    private final Ui.TrendChart chart = new Ui.TrendChart();
    private Period period = Period.DAILY;

    private final Ui.DataTable topTable = new Ui.DataTable(
            new String[]{"Product", "Units", "Revenue"},
            new int[]{SwingConstants.LEFT, SwingConstants.CENTER, SwingConstants.RIGHT});

    private final Ui.DataTable recentTable = new Ui.DataTable(
            new String[]{"Receipt", "Time", "Total"},
            new int[]{SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.RIGHT});

    public DashboardPage(Nav nav) {

        super(nav, "Dashboard", "How the store is doing right now.");

        JButton refresh = Ui.button("Refresh", Ui.ButtonKind.SECONDARY);
        refresh.addActionListener(e -> onShow());
        addAction(refresh);

        topTable.setEmptyMessage("No sales in the last 30 days.");
        recentTable.setEmptyMessage("No sales yet.");
        topTable.setWidths(220, 60, 110);
        recentTable.setWidths(170, 120, 110);

        Ui.ScrollPanel body = new Ui.ScrollPanel(new GridBagLayout());

        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.insets = new Insets(0, 0, 14, 0);

        // ---- Sales overview (full width) ----
        c.gridx = 0;
        c.gridy = 0;
        c.gridwidth = 2;
        c.weightx = 1;
        body.add(salesOverview(), c);

        // ---- Sales performance | Inventory overview ----
        c.gridy = 1;
        c.gridwidth = 1;
        c.weightx = 0.62;
        c.insets = new Insets(0, 0, 14, 7);
        body.add(performanceCard(), c);

        c.gridx = 1;
        c.weightx = 0.38;
        c.insets = new Insets(0, 7, 14, 0);
        body.add(inventoryCard(), c);

        // ---- Top selling | Recent transactions ----
        c.gridx = 0;
        c.gridy = 2;
        c.weightx = 0.5;
        c.insets = new Insets(0, 0, 4, 7);
        body.add(listCard("Top selling products", "Last 30 days", topTable), c);

        c.gridx = 1;
        c.insets = new Insets(0, 7, 4, 0);
        body.add(listCard("Recent transactions", "Latest sales", recentTable), c);

        setBody(Ui.scrollBody(body));
    }

    // -----------------------------------------------------
    // SECTIONS
    // -----------------------------------------------------

    private JComponent salesOverview() {

        Ui.Card card = card(new BorderLayout(0, 12), 14);

        card.add(Ui.label("Sales overview", Font.BOLD, 15, Theme.text()), BorderLayout.NORTH);

        JPanel row = Ui.panel(new GridLayout(1, 4, 24, 0));
        row.add(revenue);
        row.add(transactions);
        row.add(itemsSold);
        row.add(average);

        card.add(row, BorderLayout.CENTER);

        return card;
    }

    private JComponent performanceCard() {

        Ui.Card card = card(new BorderLayout(0, 10), 14);

        Ui.Segmented<Period> toggle = new Ui.Segmented<>(
                Period.values(), period, 84, p -> {
            period = p;
            loadTrend();
        });

        JPanel top = Ui.panel(new BorderLayout());
        top.add(Ui.label("Sales performance", Font.BOLD, 15, Theme.text()), BorderLayout.WEST);
        top.add(toggle, BorderLayout.EAST);

        card.add(top, BorderLayout.NORTH);
        card.add(chart, BorderLayout.CENTER);

        return card;
    }

    private JComponent inventoryCard() {

        Ui.Card card = card(new BorderLayout(0, 12), 14);

        card.add(Ui.label("Inventory overview", Font.BOLD, 15, Theme.text()), BorderLayout.NORTH);

        JPanel grid = Ui.panel(new GridLayout(3, 2, 20, 18));
        grid.add(totalProducts);
        grid.add(availableStock);
        grid.add(inventoryValue);
        grid.add(Ui.panel(null));
        grid.add(lowStock);
        grid.add(outOfStock);

        card.add(grid, BorderLayout.CENTER);

        JButton alerts = Ui.button("View stock alerts", Ui.ButtonKind.SECONDARY);
        alerts.addActionListener(e -> nav.go("alerts", null));

        card.add(Ui.row(0, alerts), BorderLayout.SOUTH);

        return card;
    }

    private JComponent listCard(String title, String hint, Ui.DataTable table) {

        Ui.Card card = card(new BorderLayout(0, 10), 14);

        JPanel top = Ui.panel(new BorderLayout());
        top.add(Ui.label(title, Font.BOLD, 15, Theme.text()), BorderLayout.WEST);
        top.add(Ui.label(hint, Font.PLAIN, 12, Theme.muted()), BorderLayout.EAST);

        JScrollPane scroll = Ui.tableScroll(table);
        scroll.setPreferredSize(new Dimension(300, 2 * table.getRowHeight() + 40 + 3 * table.getRowHeight()));

        card.add(top, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);

        return card;
    }

    // -----------------------------------------------------
    // DATA
    // -----------------------------------------------------

    @Override
    public void onShow() {

        DashboardDAO.SalesOverview sales = Dialogs.query(this, dao::today, null);

        if (sales != null) {
            revenue.set(Money.format(sales.revenue), "After discounts and refunds");
            transactions.set(String.valueOf(sales.transactions), "Completed today");
            itemsSold.set(String.valueOf(sales.itemsSold), "Units sold today");
            average.set(Money.format(sales.average), "Per transaction");
        }

        DashboardDAO.InventoryOverview inv = Dialogs.query(this, dao::inventory, null);

        if (inv != null) {
            totalProducts.set(String.valueOf(inv.totalProducts), "Active products");
            availableStock.set(String.format("%,d", inv.availableUnits), "Units on hand");
            inventoryValue.set(Money.format(inv.inventoryValue), "At selling price");
            lowStock.set(String.valueOf(inv.lowStock), "At or below reorder level");
            outOfStock.set(String.valueOf(inv.outOfStock), "Need restocking");
        }

        loadTrend();

        List<Object[]> top = new ArrayList<>();
        for (DashboardDAO.TopProduct p : Dialogs.query(this, () -> dao.topProducts(30, 5),
                new ArrayList<DashboardDAO.TopProduct>())) {
            top.add(new Object[]{p.name, p.units, p.revenue});
        }
        topTable.setRows(top);

        List<Object[]> recent = new ArrayList<>();
        for (Sale s : Dialogs.query(this, () -> saleDao.recent(5), new ArrayList<Sale>())) {
            recent.add(new Object[]{s.getReceiptNo(), s.getSaleDate(), s.getTotal()});
        }
        recentTable.setRows(recent);

        setStatus("Figures come straight from the database and are updated each time you open this page.");
    }

    private void loadTrend() {

        List<DashboardDAO.TrendPoint> points = Dialogs.query(
                this, () -> dao.trend(period), new ArrayList<DashboardDAO.TrendPoint>());

        List<String> labels = new ArrayList<>();
        List<BigDecimal> values = new ArrayList<>();
        List<String> tips = new ArrayList<>();

        for (DashboardDAO.TrendPoint p : points) {
            labels.add(p.label);
            values.add(p.revenue);
            tips.add(p.label + ": " + Money.format(p.revenue) + " from " + p.transactions
                    + (p.transactions == 1 ? " sale" : " sales"));
        }

        chart.setData(labels, values, tips);
    }
}
