package src.ui;

import src.ui.pages.sales.ReturnsPage;
import src.ui.pages.admin.SalesReportsPage;
import src.ui.pages.inventory.ProductsPage;
import src.ui.pages.settings.PreferencesPage;
import src.ui.pages.inventory.LookupPage;
import src.ui.pages.dashboard.DashboardPage;
import src.ui.pages.admin.ActivityLogsPage;
import src.ui.pages.admin.ExportReportsPage;
import src.ui.pages.admin.BackupPage;
import src.ui.pages.sales.NewSalePage;
import src.ui.pages.sales.ReceiptsPage;
import src.ui.pages.settings.AppearancePage;
import src.ui.pages.inventory.StockAlertsPage;
import src.ui.pages.admin.UsersPage;
import src.ui.pages.sales.SalesHistoryPage;
import src.ui.pages.settings.AccountPage;
import src.ui.pages.inventory.InventoryLogsPage;
import src.ui.pages.Page;

import src.dao.LookupDAO.Kind;
import src.security.Permission;
import src.security.Session;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/**
 * The map of the whole application: every screen, which section it belongs to,
 * and which permission it needs. The sidebar is built from this list.
 */
public final class PageRegistry {

    public static final String DASHBOARD = "Dashboard";
    public static final String SALES = "Sales Management";
    public static final String INVENTORY = "Inventory Management";
    public static final String ADMIN = "Reports & Administration";
    public static final String SETTINGS = "Settings";

    public static final List<String> GROUPS =
            Collections.unmodifiableList(Arrays.asList(DASHBOARD, SALES, INVENTORY, ADMIN, SETTINGS));

    public static final class Entry {

        public final String id;
        public final String group;
        public final String label;
        private final Permission permission;     // null = everyone who is signed in
        private final Function<Page.Nav, Page> factory;

        Entry(String id, String group, String label, Permission permission, Function<Page.Nav, Page> factory) {
            this.id = id;
            this.group = group;
            this.label = label;
            this.permission = permission;
            this.factory = factory;
        }

        public boolean allowed() {
            return permission == null || Session.can(permission);
        }

        public Page create(Page.Nav nav) {
            return factory.apply(nav);
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final List<Entry> ALL = Collections.unmodifiableList(Arrays.asList(

            new Entry("dashboard", DASHBOARD, "Dashboard", Permission.DASHBOARD_VIEW, DashboardPage::new),

            new Entry("sale", SALES, "New Sale", Permission.SALE_CREATE, NewSalePage::new),
            new Entry("history", SALES, "Sales History", Permission.SALES_HISTORY_VIEW, SalesHistoryPage::new),
            new Entry("receipts", SALES, "Receipts", Permission.RECEIPT_VIEW, ReceiptsPage::new),
            new Entry("returns", SALES, "Returns & Refunds", Permission.RETURN_PROCESS, ReturnsPage::new),

            new Entry("products", INVENTORY, "Products", Permission.PRODUCT_VIEW, ProductsPage::new),
            new Entry("categories", INVENTORY, "Categories", Permission.PRODUCT_VIEW,
                    nav -> new LookupPage(nav, Kind.CATEGORY)),
            new Entry("brands", INVENTORY, "Brands", Permission.PRODUCT_VIEW,
                    nav -> new LookupPage(nav, Kind.BRAND)),
            new Entry("suppliers", INVENTORY, "Suppliers", Permission.PRODUCT_VIEW,
                    nav -> new LookupPage(nav, Kind.SUPPLIER)),
            new Entry("alerts", INVENTORY, "Stock Alerts", Permission.STOCK_ALERT_VIEW, StockAlertsPage::new),
            new Entry("stocklogs", INVENTORY, "Inventory Logs", Permission.INVENTORY_LOG_VIEW,
                    InventoryLogsPage::new),

            new Entry("reports", ADMIN, "Sales Reports", Permission.REPORT_VIEW, SalesReportsPage::new),
            new Entry("export", ADMIN, "Export Reports", Permission.REPORT_EXPORT, ExportReportsPage::new),
            new Entry("users", ADMIN, "User Management", Permission.USER_MANAGE, UsersPage::new),
            new Entry("activity", ADMIN, "Activity Logs", Permission.ACTIVITY_LOG_VIEW, ActivityLogsPage::new),
            new Entry("backup", ADMIN, "Backup & Restore", Permission.BACKUP_MANAGE, BackupPage::new),

            new Entry("appearance", SETTINGS, "Appearance", null, AppearancePage::new),
            new Entry("account", SETTINGS, "Account", null, AccountPage::new),
            new Entry("preferences", SETTINGS, "Preferences", null, PreferencesPage::new)
    ));

    private PageRegistry() {
    }

    public static Entry find(String id) {

        for (Entry e : ALL) {
            if (e.id.equals(id)) {
                return e;
            }
        }

        return null;
    }

    /** Screens the signed-in account may open, in menu order. */
    public static List<Entry> visible() {

        List<Entry> list = new ArrayList<>();

        for (Entry e : ALL) {
            if (e.allowed()) {
                list.add(e);
            }
        }

        return list;
    }

    public static List<Entry> visibleIn(String group) {

        List<Entry> list = new ArrayList<>();

        for (Entry e : visible()) {
            if (e.group.equals(group)) {
                list.add(e);
            }
        }

        return list;
    }

    /** First screen the account may use; used when the saved start page is not allowed. */
    public static Entry firstAllowed() {
        List<Entry> v = visible();
        return v.isEmpty() ? null : v.get(0);
    }
}
