package src.service;

import src.dao.ActivityLogDAO;
import src.dao.DashboardDAO.Period;
import src.dao.InventoryLogDAO;
import src.dao.ReportDAO;
import src.dao.ReportDAO.ProductSalesRow;
import src.dao.ReportDAO.StockRow;
import src.dao.ReportDAO.SummaryRow;
import src.dao.SaleDAO;
import src.model.ActivityLog;
import src.model.InventoryLog;
import src.model.Sale;
import src.model.SaleReturn;
import src.security.Permission;
import src.security.Session;
import src.util.Dates;
import src.util.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Builds reports from live database data.
 * REVENUE = what was kept after discounts and refunds.
 * PROFIT  = revenue minus cost, counted ONLY for products that had a cost price when sold.
 */
public class ReportService {

    public enum Type {
        SALES_DAILY("Sales summary - daily", true),
        SALES_WEEKLY("Sales summary - weekly", true),
        SALES_MONTHLY("Sales summary - monthly", true),
        SALES_TRANSACTIONS("Sales transactions", true),
        PRODUCT_SALES("Sales by product", true),
        RETURNS("Returns and refunds", true),
        STOCK_LEVELS("Current stock levels", false),
        LOW_STOCK("Low and out-of-stock products", false),
        INVENTORY_MOVEMENTS("Inventory movements", true),
        ACTIVITY("Activity log", true);

        public final String label;
        public final boolean usesDates;

        Type(String label, boolean usesDates) {
            this.label = label;
            this.usesDates = usesDates;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final int MAX_ROWS = 20000;

    private final ReportDAO dao = new ReportDAO();
    private final SaleDAO sales = new SaleDAO();

    public ReportData build(Type type, LocalDate from, LocalDate to) {

        Session.require(Permission.REPORT_VIEW);

        if (type == Type.ACTIVITY) {
            Session.require(Permission.ACTIVITY_LOG_VIEW);
        }

        if (type.usesDates) {
            if (from == null || to == null) {
                throw new BusinessException("Please choose a start and end date.");
            }
            if (to.isBefore(from)) {
                throw new BusinessException("The end date cannot be before the start date.");
            }
            if (from.plusYears(5).isBefore(to)) {
                throw new BusinessException("Please choose a range of 5 years or less.");
            }
        }

        try {
            ReportData data;

            switch (type) {
                case SALES_DAILY: data = salesSummary(Period.DAILY, from, to); break;
                case SALES_WEEKLY: data = salesSummary(Period.WEEKLY, from, to); break;
                case SALES_MONTHLY: data = salesSummary(Period.MONTHLY, from, to); break;
                case SALES_TRANSACTIONS: data = transactions(from, to); break;
                case PRODUCT_SALES: data = productSales(from, to); break;
                case RETURNS: data = returns(from, to); break;
                case STOCK_LEVELS: data = stock(false); break;
                case LOW_STOCK: data = stock(true); break;
                case INVENTORY_MOVEMENTS: data = movements(from, to); break;
                default: data = activity(from, to); break;
            }

            data.subtitle = (type.usesDates ? Dates.format(from) + " to " + Dates.format(to) + "   |   " : "")
                    + "Generated " + Dates.format(java.time.LocalDateTime.now());

            return data;

        } catch (SQLException e) {
            throw BusinessException.database(e);
        }
    }

    // =====================================================
    // SALES SUMMARY
    // =====================================================

    private String periodLabel(Period period, LocalDate start) {
        switch (period) {
            case WEEKLY: return "Week of " + Dates.format(start);
            case MONTHLY: return start.getYear() + "-" + String.format("%02d", start.getMonthValue());
            default: return Dates.format(start);
        }
    }

    private ReportData salesSummary(Period period, LocalDate from, LocalDate to) throws SQLException {

        List<SummaryRow> list = dao.salesSummary(period, from, to);

        ReportData r = new ReportData("Sales Report - " + period.label,
                period == Period.DAILY ? "Date" : period == Period.WEEKLY ? "Week" : "Month",
                "Transactions", "Items sold", "Gross sales", "Discounts",
                "Refunds", "Net revenue", "Profit");

        int tx = 0, items = 0;
        BigDecimal gross = Money.ZERO, disc = Money.ZERO, refunds = Money.ZERO, net = Money.ZERO;
        BigDecimal profit = Money.ZERO, covered = Money.ZERO;
        boolean anyProfit = false;

        for (SummaryRow s : list) {

            r.row(periodLabel(period, s.start), s.transactions, s.itemsSold, s.gross, s.discounts,
                    s.refunds, s.net, s.profit == null ? "n/a" : s.profit);

            tx += s.transactions;
            items += s.itemsSold;
            gross = gross.add(s.gross);
            disc = disc.add(s.discounts);
            refunds = refunds.add(s.refunds);
            net = net.add(s.net);
            covered = covered.add(s.revenueWithCost);

            if (s.profit != null) {
                profit = profit.add(s.profit);
                anyProfit = true;
            }
        }

        if (!list.isEmpty()) {
            r.row("TOTAL", tx, items, gross, disc, refunds, net, anyProfit ? profit : "n/a");
        }

        r.summary("Net revenue (after discounts and refunds)", net);
        r.summary("Transactions", tx);
        r.summary("Items sold", items);
        r.summary("Average per transaction", tx == 0 ? Money.ZERO
                : net.divide(BigDecimal.valueOf(tx), 2, RoundingMode.HALF_UP));

        if (anyProfit) {
            r.summary("Profit (known costs only)", profit);

            if (net.signum() > 0) {
                int pct = covered.multiply(BigDecimal.valueOf(100)).divide(net, 0, RoundingMode.HALF_UP).intValue();
                r.note = "Profit covers " + Math.min(pct, 100) + "% of net revenue. Sales of products without a "
                        + "cost price are not included in profit. Revenue is not profit.";
            }
        } else {
            r.summary("Profit", "Not available");
            r.note = "Profit is not calculated because none of these sales had a product cost price. "
                    + "Enter cost prices in Products to see profit. Revenue is not profit.";
        }

        return r;
    }

    // =====================================================
    // OTHER REPORTS
    // =====================================================

    private ReportData transactions(LocalDate from, LocalDate to) throws SQLException {

        SaleDAO.Filter f = new SaleDAO.Filter();
        f.from = from;
        f.to = to;
        f.limit = MAX_ROWS;

        ReportData r = new ReportData("Sales Transactions", "Receipt", "Date", "Cashier", "Payment",
                "Subtotal (PHP)", "Discount (PHP)", "Total (PHP)", "Refunded (PHP)", "Status");

        BigDecimal total = Money.ZERO, refunded = Money.ZERO;

        for (Sale s : sales.search(f)) {
            r.row(s.getReceiptNo(), s.getSaleDate(), s.getCashierName(),
                    SaleService.PaymentMethod.fromDb(s.getPaymentMethod()).label,
                    s.getSubtotal(), s.getDiscountAmount(), s.getTotal(), s.getRefundedTotal(), s.getStatusLabel());
            total = total.add(s.getTotal());
            refunded = refunded.add(s.getRefundedTotal());
        }

        r.summary("Transactions", r.rows.size());
        r.summary("Total sales", total);
        r.summary("Refunded", refunded);
        r.summary("Net revenue", total.subtract(refunded));

        return r;
    }

    private ReportData productSales(LocalDate from, LocalDate to) throws SQLException {

        ReportData r = new ReportData("Sales by Product", "Product", "Units sold", "Net revenue", "Profit");

        BigDecimal revenue = Money.ZERO;
        int units = 0;

        for (ProductSalesRow p : dao.productSales(from, to)) {
            r.row(p.name, p.units, p.revenue, p.profit == null ? "n/a" : p.profit);
            revenue = revenue.add(p.revenue);
            units += p.units;
        }

        r.summary("Units sold", units);
        r.summary("Net revenue", revenue);
        r.note = "Profit shows n/a for products that had no cost price when they were sold.";

        return r;
    }

    private ReportData returns(LocalDate from, LocalDate to) throws SQLException {

        ReportData r = new ReportData("Returns and Refunds", "Return", "Original receipt", "Date", "Processed by",
                "Items", "Refund (PHP)", "Refund method", "Reason");

        BigDecimal total = Money.ZERO;

        for (SaleReturn s : sales.searchReturns(null, from, to, MAX_ROWS)) {
            int items = 0;
            for (SaleReturn.Item i : s.getItems()) {
                items += i.getQuantity();
            }
            r.row(s.getReturnNo(), s.getReceiptNo(), s.getReturnDate(), s.getProcessedBy(), items,
                    s.getRefundTotal(), SaleService.PaymentMethod.fromDb(s.getRefundMethod()).label, s.getReason());
            total = total.add(s.getRefundTotal());
        }

        r.summary("Returns", r.rows.size());
        r.summary("Total refunded", total);

        return r;
    }

    private ReportData stock(boolean onlyAlerts) throws SQLException {

        ReportData r = new ReportData(onlyAlerts ? "Low and Out-of-Stock Products" : "Current Stock Levels",
                "Product", "Category", "Brand", "Supplier", "Unit", "In stock", "Reorder at",
                "Price (PHP)", "Cost (PHP)", "Stock value (PHP)");

        BigDecimal retail = Money.ZERO, costValue = Money.ZERO;
        long units = 0;
        int unknownCost = 0;

        for (StockRow s : dao.stockLevels(onlyAlerts)) {

            BigDecimal value = s.price.multiply(BigDecimal.valueOf(Math.max(s.quantity, 0)));

            r.row(s.name, s.category, s.brand, s.supplier, s.unit, s.quantity, s.reorderLevel,
                    s.price, s.cost == null ? "n/a" : Money.round(s.cost), value);

            retail = retail.add(value);
            units += Math.max(s.quantity, 0);

            if (s.cost == null) {
                unknownCost++;
            } else {
                costValue = costValue.add(s.cost.multiply(BigDecimal.valueOf(Math.max(s.quantity, 0))));
            }
        }

        r.summary("Products", r.rows.size());
        r.summary("Units in stock", units);
        r.summary("Stock value at selling price", retail);

        if (!onlyAlerts) {
            r.summary("Stock value at cost (known costs only)", Money.round(costValue));
            if (unknownCost > 0) {
                r.note = unknownCost + " product(s) have no cost price, so they are not in the cost value.";
            }
        }

        return r;
    }

    private ReportData movements(LocalDate from, LocalDate to) throws SQLException {

        ReportData r = new ReportData("Inventory Movements", "Date", "Product", "Type", "Change",
                "Before", "After", "Reference", "Note", "User");

        for (InventoryLog l : new InventoryLogDAO().search(null, null, from, to, MAX_ROWS)) {
            r.row(l.getCreatedAt(), l.getProductName(), InventoryLog.label(l.getChangeType()), l.getQuantityChange(),
                    l.getQuantityBefore(), l.getQuantityAfter(), l.getReference(), l.getNote(), l.getUsername());
        }

        r.summary("Movements", r.rows.size());

        return r;
    }

    private ReportData activity(LocalDate from, LocalDate to) throws SQLException {

        ReportData r = new ReportData("Activity Log", "Date", "User", "Action", "Details");

        for (ActivityLog a : new ActivityLogDAO().search(null, null, from, to, MAX_ROWS)) {
            r.row(a.getCreatedAt(), a.getUsername(), a.getAction(), a.getDetails());
        }

        r.summary("Entries", r.rows.size());

        return r;
    }
}
