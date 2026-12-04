package src.dao;

import src.db.DatabaseConnection;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Live numbers for the dashboard. Everything is calculated from the database;
 * nothing is stored or simulated. Revenue is always AFTER refunds.
 */
public class DashboardDAO {

    public enum Period {
        DAILY("Daily"),
        WEEKLY("Weekly"),
        MONTHLY("Monthly");

        public final String label;

        Period(String label) {
            this.label = label;
        }

        /** SQL expression that turns a datetime column into the first day of its period. */
        public String bucketSql(String column) {
            switch (this) {
                case WEEKLY:
                    return "DATE_SUB(DATE(" + column + "), INTERVAL WEEKDAY(" + column + ") DAY)";
                case MONTHLY:
                    return "DATE_FORMAT(" + column + ", '%Y-%m-01')";
                default:
                    return "DATE(" + column + ")";
            }
        }

        public LocalDate startOf(LocalDate d) {
            switch (this) {
                case WEEKLY:
                    return d.minusDays(d.getDayOfWeek().getValue() - 1L);
                case MONTHLY:
                    return d.withDayOfMonth(1);
                default:
                    return d;
            }
        }

        public LocalDate next(LocalDate d) {
            switch (this) {
                case WEEKLY:
                    return d.plusWeeks(1);
                case MONTHLY:
                    return d.plusMonths(1);
                default:
                    return d.plusDays(1);
            }
        }

        public String format(LocalDate start) {
            switch (this) {
                case WEEKLY:
                    return start.format(DateTimeFormatter.ofPattern("MMM d"));
                case MONTHLY:
                    return start.format(DateTimeFormatter.ofPattern("MMM yy"));
                default:
                    return start.format(DateTimeFormatter.ofPattern("MMM d"));
            }
        }
    }

    public static class SalesOverview {
        public BigDecimal revenue = BigDecimal.ZERO;
        public int transactions;
        public int itemsSold;
        public BigDecimal average = BigDecimal.ZERO;
    }

    public static class InventoryOverview {
        public int totalProducts;
        public long availableUnits;
        public BigDecimal inventoryValue = BigDecimal.ZERO;
        public int lowStock;
        public int outOfStock;
    }

    public static class TrendPoint {
        public LocalDate start;
        public String label;
        public BigDecimal revenue = BigDecimal.ZERO;
        public int transactions;
    }

    public static class TopProduct {
        public String name;
        public int units;
        public BigDecimal revenue;
    }

    // =====================================================
    // TODAY
    // =====================================================

    public SalesOverview today() throws SQLException {

        SalesOverview o = new SalesOverview();

        try (Connection conn = DatabaseConnection.getConnection()) {

            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(
                         "SELECT COALESCE(SUM(total - refunded_total), 0), COUNT(*) FROM sales "
                                 + "WHERE DATE(sale_date) = CURDATE() AND status <> 'REFUNDED'")) {
                if (rs.next()) {
                    o.revenue = rs.getBigDecimal(1).setScale(2, RoundingMode.HALF_UP);
                    o.transactions = rs.getInt(2);
                }
            }

            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(
                         "SELECT COALESCE(SUM(i.quantity - i.returned_qty), 0) FROM sale_items i "
                                 + "JOIN sales s ON s.id = i.sale_id WHERE DATE(s.sale_date) = CURDATE()")) {
                if (rs.next()) {
                    o.itemsSold = rs.getInt(1);
                }
            }
        }

        if (o.transactions > 0) {
            o.average = o.revenue.divide(BigDecimal.valueOf(o.transactions), 2, RoundingMode.HALF_UP);
        }

        return o;
    }

    // =====================================================
    // TREND (daily / weekly / monthly)
    // =====================================================

    public List<TrendPoint> trend(Period period) throws SQLException {

        int buckets = period == Period.DAILY ? 14 : period == Period.WEEKLY ? 8 : 12;

        try (Connection conn = DatabaseConnection.getConnection()) {

            // Use the database's own "today", so dates match the stored sale times
            LocalDate today;
            try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery("SELECT CURDATE()")) {
                rs.next();
                today = rs.getDate(1).toLocalDate();
            }

            LocalDate first = period.startOf(today);
            for (int i = 1; i < buckets; i++) {
                first = period == Period.DAILY ? first.minusDays(1)
                        : period == Period.WEEKLY ? first.minusWeeks(1)
                        : first.minusMonths(1);
            }

            String bucket = period.bucketSql("sale_date");

            String sql = "SELECT " + bucket + " AS b, COALESCE(SUM(total - refunded_total), 0), "
                    + "SUM(CASE WHEN status <> 'REFUNDED' THEN 1 ELSE 0 END) "
                    + "FROM sales WHERE DATE(sale_date) >= ? GROUP BY b";

            Map<LocalDate, TrendPoint> found = new HashMap<>();

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setDate(1, Date.valueOf(first));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        TrendPoint p = new TrendPoint();
                        p.start = rs.getDate(1).toLocalDate();
                        p.revenue = rs.getBigDecimal(2).setScale(2, RoundingMode.HALF_UP);
                        p.transactions = rs.getInt(3);
                        found.put(p.start, p);
                    }
                }
            }

            // Fill days/weeks/months with no sales so the chart has no gaps
            List<TrendPoint> result = new ArrayList<>();
            LocalDate d = first;

            for (int i = 0; i < buckets; i++) {
                TrendPoint p = found.get(d);
                if (p == null) {
                    p = new TrendPoint();
                    p.start = d;
                }
                p.label = period.format(d);
                result.add(p);
                d = period.next(d);
            }

            return result;
        }
    }

    // =====================================================
    // INVENTORY
    // =====================================================

    public InventoryOverview inventory() throws SQLException {

        InventoryOverview o = new InventoryOverview();

        String sql = "SELECT COUNT(*), COALESCE(SUM(CASE WHEN quantity > 0 THEN quantity ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN quantity > 0 THEN price * quantity ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN quantity > 0 AND quantity <= reorder_level THEN 1 ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN quantity <= 0 THEN 1 ELSE 0 END), 0) "
                + "FROM products WHERE archived = 0";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            if (rs.next()) {
                o.totalProducts = rs.getInt(1);
                o.availableUnits = rs.getLong(2);
                o.inventoryValue = rs.getBigDecimal(3).setScale(2, RoundingMode.HALF_UP);
                o.lowStock = rs.getInt(4);
                o.outOfStock = rs.getInt(5);
            }
        }

        return o;
    }

    // =====================================================
    // TOP PRODUCTS
    // =====================================================

    public List<TopProduct> topProducts(int days, int limit) throws SQLException {

        List<TopProduct> list = new ArrayList<>();

        String sql = "SELECT i.product_name, SUM(i.quantity - i.returned_qty) AS units, "
                + "SUM(i.line_total - i.refunded_amount) AS revenue "
                + "FROM sale_items i JOIN sales s ON s.id = i.sale_id "
                + "WHERE s.sale_date >= DATE_SUB(CURDATE(), INTERVAL ? DAY) "
                + "GROUP BY i.product_id, i.product_name HAVING units > 0 "
                + "ORDER BY units DESC, revenue DESC LIMIT ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, days);
            ps.setInt(2, limit);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    TopProduct t = new TopProduct();
                    t.name = rs.getString(1);
                    t.units = rs.getInt(2);
                    t.revenue = rs.getBigDecimal(3).setScale(2, RoundingMode.HALF_UP);
                    list.add(t);
                }
            }
        }

        return list;
    }
}
