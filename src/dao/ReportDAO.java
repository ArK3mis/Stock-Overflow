package src.dao;

import src.dao.DashboardDAO.Period;
import src.db.DatabaseConnection;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** SQL behind the reports. Money is always net of refunds. Profit is only counted where a cost price was known. */
public class ReportDAO {

    public static class SummaryRow {
        public LocalDate start;
        public int transactions;
        public int itemsSold;
        public BigDecimal gross = BigDecimal.ZERO;      // before discounts
        public BigDecimal discounts = BigDecimal.ZERO;
        public BigDecimal refunds = BigDecimal.ZERO;
        public BigDecimal net = BigDecimal.ZERO;        // revenue after discounts and refunds
        public BigDecimal profit;                       // null = no cost data at all
        public BigDecimal revenueWithCost = BigDecimal.ZERO;   // revenue of lines whose cost was known
    }

    public static class ProductSalesRow {
        public String name;
        public int units;
        public BigDecimal revenue = BigDecimal.ZERO;
        public BigDecimal profit;                       // null = cost unknown
    }

    public static class StockRow {
        public int id;
        public String name, category, brand, supplier, unit;
        public int quantity, reorderLevel;
        public BigDecimal price, cost;                  // cost may be null
    }

    private static BigDecimal money(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v.setScale(2, RoundingMode.HALF_UP);
    }

    // =====================================================
    // SALES SUMMARY BY DAY / WEEK / MONTH
    // =====================================================

    public List<SummaryRow> salesSummary(Period period, LocalDate from, LocalDate to) throws SQLException {

        Map<LocalDate, SummaryRow> rows = new LinkedHashMap<>();

        String salesSql = "SELECT " + period.bucketSql("sale_date") + " AS b, "
                + "SUM(CASE WHEN status <> 'REFUNDED' THEN 1 ELSE 0 END), SUM(subtotal), SUM(discount_amount), "
                + "SUM(refunded_total), SUM(total - refunded_total) "
                + "FROM sales WHERE DATE(sale_date) BETWEEN ? AND ? GROUP BY b ORDER BY b";

        String itemSql = "SELECT " + period.bucketSql("s.sale_date") + " AS b, "
                + "SUM(i.quantity - i.returned_qty), "
                + "SUM(CASE WHEN i.unit_cost IS NOT NULL THEN (i.line_total - i.refunded_amount) "
                + "  - i.unit_cost * (i.quantity - i.restocked_qty) END), "
                + "SUM(CASE WHEN i.unit_cost IS NOT NULL THEN i.line_total - i.refunded_amount ELSE 0 END), "
                + "SUM(CASE WHEN i.unit_cost IS NOT NULL THEN 1 ELSE 0 END) "
                + "FROM sale_items i JOIN sales s ON s.id = i.sale_id "
                + "WHERE DATE(s.sale_date) BETWEEN ? AND ? GROUP BY b";

        try (Connection conn = DatabaseConnection.getConnection()) {

            try (PreparedStatement ps = conn.prepareStatement(salesSql)) {
                ps.setDate(1, Date.valueOf(from));
                ps.setDate(2, Date.valueOf(to));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        SummaryRow r = new SummaryRow();
                        r.start = rs.getDate(1).toLocalDate();
                        r.transactions = rs.getInt(2);
                        r.gross = money(rs.getBigDecimal(3));
                        r.discounts = money(rs.getBigDecimal(4));
                        r.refunds = money(rs.getBigDecimal(5));
                        r.net = money(rs.getBigDecimal(6));
                        rows.put(r.start, r);
                    }
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(itemSql)) {
                ps.setDate(1, Date.valueOf(from));
                ps.setDate(2, Date.valueOf(to));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        SummaryRow r = rows.get(rs.getDate(1).toLocalDate());
                        if (r != null) {
                            r.itemsSold = rs.getInt(2);
                            r.revenueWithCost = money(rs.getBigDecimal(4));
                            if (rs.getInt(5) > 0) {
                                r.profit = money(rs.getBigDecimal(3));
                            }
                        }
                    }
                }
            }
        }

        return new ArrayList<>(rows.values());
    }

    // =====================================================
    // SALES BY PRODUCT
    // =====================================================

    public List<ProductSalesRow> productSales(LocalDate from, LocalDate to) throws SQLException {

        List<ProductSalesRow> list = new ArrayList<>();

        String sql = "SELECT i.product_name, SUM(i.quantity - i.returned_qty) AS units, "
                + "SUM(i.line_total - i.refunded_amount) AS revenue, "
                + "SUM(CASE WHEN i.unit_cost IS NOT NULL THEN (i.line_total - i.refunded_amount) "
                + "  - i.unit_cost * (i.quantity - i.restocked_qty) END) AS profit, "
                + "SUM(CASE WHEN i.unit_cost IS NOT NULL THEN 1 ELSE 0 END) AS known "
                + "FROM sale_items i JOIN sales s ON s.id = i.sale_id "
                + "WHERE DATE(s.sale_date) BETWEEN ? AND ? "
                + "GROUP BY i.product_id, i.product_name ORDER BY revenue DESC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, Date.valueOf(from));
            ps.setDate(2, Date.valueOf(to));

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ProductSalesRow r = new ProductSalesRow();
                    r.name = rs.getString(1);
                    r.units = rs.getInt(2);
                    r.revenue = money(rs.getBigDecimal(3));
                    r.profit = rs.getInt(5) > 0 ? money(rs.getBigDecimal(4)) : null;
                    list.add(r);
                }
            }
        }

        return list;
    }

    // =====================================================
    // CURRENT STOCK
    // =====================================================

    public List<StockRow> stockLevels(boolean onlyAlerts) throws SQLException {

        List<StockRow> list = new ArrayList<>();

        String sql = "SELECT p.id, p.name, c.name AS category, b.name AS brand, s.name AS supplier, p.unit, "
                + "p.quantity, p.reorder_level, p.price, p.cost_price "
                + "FROM products p "
                + "LEFT JOIN categories c ON c.id = p.category_id "
                + "LEFT JOIN brands b ON b.id = p.brand_id "
                + "LEFT JOIN suppliers s ON s.id = p.supplier_id "
                + "WHERE p.archived = 0 "
                + (onlyAlerts ? "AND p.quantity <= p.reorder_level " : "")
                + "ORDER BY p.name";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            while (rs.next()) {
                StockRow r = new StockRow();
                r.id = rs.getInt("id");
                r.name = rs.getString("name");
                r.category = rs.getString("category");
                r.brand = rs.getString("brand");
                r.supplier = rs.getString("supplier");
                r.unit = rs.getString("unit");
                r.quantity = rs.getInt("quantity");
                r.reorderLevel = rs.getInt("reorder_level");
                r.price = money(rs.getBigDecimal("price"));
                r.cost = rs.getBigDecimal("cost_price");
                list.add(r);
            }
        }

        return list;
    }
}
