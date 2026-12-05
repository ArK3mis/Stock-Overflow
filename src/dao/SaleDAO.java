package src.dao;

import src.db.DatabaseConnection;
import src.model.Sale;
import src.model.SaleItem;
import src.model.SaleReturn;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Reads sales and returns. Saving a sale is done by SaleService (one transaction). */
public class SaleDAO {

    /** Search options for the Sales History screen. */
    public static class Filter {
        public String text;        // receipt number or cashier
        public LocalDate from;
        public LocalDate to;
        public String payment;     // null = any
        public String status;      // null = any
        public int limit = 500;
    }

    // =====================================================
    // MAPPING
    // =====================================================

    private static Sale mapSale(ResultSet rs) throws SQLException {

        Sale s = new Sale();
        s.setId(rs.getInt("id"));
        s.setReceiptNo(rs.getString("receipt_no"));
        s.setSaleDate(rs.getTimestamp("sale_date").toLocalDateTime());
        int uid = rs.getInt("user_id");
        s.setUserId(rs.wasNull() ? null : uid);
        s.setCashierName(rs.getString("cashier_name"));
        s.setSubtotal(rs.getBigDecimal("subtotal"));
        s.setDiscountType(rs.getString("discount_type"));
        s.setDiscountValue(rs.getBigDecimal("discount_value"));
        s.setDiscountAmount(rs.getBigDecimal("discount_amount"));
        s.setTotal(rs.getBigDecimal("total"));
        s.setPaymentMethod(rs.getString("payment_method"));
        s.setPaymentReference(rs.getString("payment_reference"));
        s.setAmountTendered(rs.getBigDecimal("amount_tendered"));
        s.setChangeAmount(rs.getBigDecimal("change_amount"));
        s.setRefundedTotal(rs.getBigDecimal("refunded_total"));
        s.setStatus(rs.getString("status"));
        return s;
    }

    public static SaleItem mapItem(ResultSet rs) throws SQLException {

        SaleItem i = new SaleItem();
        i.setId(rs.getInt("id"));
        i.setSaleId(rs.getInt("sale_id"));
        int pid = rs.getInt("product_id");
        i.setProductId(rs.wasNull() ? null : pid);
        i.setProductName(rs.getString("product_name"));
        i.setUnit(rs.getString("unit"));
        i.setUnitPrice(rs.getBigDecimal("unit_price"));
        i.setUnitCost(rs.getBigDecimal("unit_cost"));
        i.setQuantity(rs.getInt("quantity"));
        i.setLineSubtotal(rs.getBigDecimal("line_subtotal"));
        i.setLineDiscount(rs.getBigDecimal("line_discount"));
        i.setLineTotal(rs.getBigDecimal("line_total"));
        i.setReturnedQty(rs.getInt("returned_qty"));
        i.setRestockedQty(rs.getInt("restocked_qty"));
        i.setRefundedAmount(rs.getBigDecimal("refunded_amount"));
        return i;
    }

    public static List<SaleItem> loadItems(Connection conn, int saleId, boolean lock) throws SQLException {

        List<SaleItem> items = new ArrayList<>();

        String sql = "SELECT * FROM sale_items WHERE sale_id = ? ORDER BY id" + (lock ? " FOR UPDATE" : "");

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, saleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(mapItem(rs));
                }
            }
        }

        return items;
    }

    // =====================================================
    // SALES
    // =====================================================

    /** Sale with its items, or null. */
    public Sale findById(int id) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return findById(conn, id, false);
        }
    }

    public Sale findById(Connection conn, int id, boolean lock) throws SQLException {

        Sale sale = null;

        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM sales WHERE id = ?" + (lock ? " FOR UPDATE" : ""))) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    sale = mapSale(rs);
                }
            }
        }

        if (sale != null) {
            sale.setItems(loadItems(conn, id, lock));
        }

        return sale;
    }

    public Sale findByReceiptNo(String receiptNo) throws SQLException {

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id FROM sales WHERE receipt_no = ?")) {

            ps.setString(1, receiptNo == null ? "" : receiptNo.trim());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return findById(conn, rs.getInt(1), false);
                }
            }
        }

        return null;
    }

    /** Header rows only (no items), newest first. */
    public List<Sale> search(Filter f) throws SQLException {

        List<Sale> list = new ArrayList<>();
        List<Object> params = new ArrayList<>();

        StringBuilder sql = new StringBuilder("SELECT * FROM sales WHERE 1=1");

        if (f.text != null && !f.text.trim().isEmpty()) {
            sql.append(" AND (receipt_no LIKE ? OR cashier_name LIKE ?)");
            String like = ProductDAO.likePattern(f.text);
            params.add(like);
            params.add(like);
        }
        if (f.from != null) {
            sql.append(" AND DATE(sale_date) >= ?");
            params.add(Date.valueOf(f.from));
        }
        if (f.to != null) {
            sql.append(" AND DATE(sale_date) <= ?");
            params.add(Date.valueOf(f.to));
        }
        if (f.payment != null && !f.payment.isEmpty()) {
            sql.append(" AND payment_method = ?");
            params.add(f.payment);
        }
        if (f.status != null && !f.status.isEmpty()) {
            sql.append(" AND status = ?");
            params.add(f.status);
        }

        sql.append(" ORDER BY sale_date DESC, id DESC LIMIT ?");
        params.add(f.limit);

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapSale(rs));
                }
            }
        }

        return list;
    }

    /**
     * Every sale from the last "days" days (database clock), newest first.
     * Used by Returns & Refunds so new sales show up without typing a receipt number.
     * An optional text filter matches the receipt number or cashier.
     */
    public List<Sale> withinDays(int days, String text, int limit) throws SQLException {

        List<Sale> list = new ArrayList<>();

        StringBuilder sql = new StringBuilder(
                "SELECT * FROM sales WHERE sale_date >= (NOW() - INTERVAL ? DAY)");

        boolean hasText = text != null && !text.trim().isEmpty();

        if (hasText) {
            sql.append(" AND (receipt_no LIKE ? OR cashier_name LIKE ?)");
        }

        sql.append(" ORDER BY sale_date DESC, id DESC LIMIT ?");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            int i = 1;
            ps.setInt(i++, days);

            if (hasText) {
                String like = ProductDAO.likePattern(text);
                ps.setString(i++, like);
                ps.setString(i++, like);
            }

            ps.setInt(i, limit);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapSale(rs));
                }
            }
        }

        return list;
    }

    /** True when the sale was made within the last "days" days (database clock). */
    public boolean isWithinDays(Connection conn, int saleId, int days) throws SQLException {

        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT 1 FROM sales WHERE id = ? AND sale_date >= (NOW() - INTERVAL ? DAY)")) {

            ps.setInt(1, saleId);
            ps.setInt(2, days);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public List<Sale> recent(int limit) throws SQLException {
        Filter f = new Filter();
        f.limit = limit;
        return search(f);
    }

    // =====================================================
    // RETURNS
    // =====================================================

    private static SaleReturn mapReturn(ResultSet rs) throws SQLException {

        SaleReturn r = new SaleReturn();
        r.setId(rs.getInt("id"));
        r.setReturnNo(rs.getString("return_no"));
        r.setSaleId(rs.getInt("sale_id"));
        r.setReceiptNo(rs.getString("receipt_no"));
        r.setReturnDate(rs.getTimestamp("return_date").toLocalDateTime());
        r.setProcessedBy(rs.getString("processed_by"));
        r.setReason(rs.getString("reason"));
        r.setRefundMethod(rs.getString("refund_method"));
        r.setRefundTotal(rs.getBigDecimal("refund_total"));
        return r;
    }

    private static void loadReturnItems(Connection conn, SaleReturn r) throws SQLException {

        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM sale_return_items WHERE return_id = ? ORDER BY id")) {
            ps.setInt(1, r.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    SaleReturn.Item item = new SaleReturn.Item();
                    item.setSaleItemId(rs.getInt("sale_item_id"));
                    int pid = rs.getInt("product_id");
                    item.setProductId(rs.wasNull() ? null : pid);
                    item.setProductName(rs.getString("product_name"));
                    item.setQuantity(rs.getInt("quantity"));
                    item.setRefundAmount(rs.getBigDecimal("refund_amount"));
                    item.setRestocked(rs.getInt("restocked") != 0);
                    r.getItems().add(item);
                }
            }
        }
    }

    /** Returns (with items) for a date range and/or a receipt/return number, newest first. */
    public List<SaleReturn> searchReturns(String text, LocalDate from, LocalDate to, int limit)
            throws SQLException {

        List<SaleReturn> list = new ArrayList<>();
        List<Object> params = new ArrayList<>();

        StringBuilder sql = new StringBuilder(
                "SELECT r.*, s.receipt_no FROM sale_returns r JOIN sales s ON s.id = r.sale_id WHERE 1=1");

        if (text != null && !text.trim().isEmpty()) {
            sql.append(" AND (r.return_no LIKE ? OR s.receipt_no LIKE ? OR r.reason LIKE ?)");
            String like = ProductDAO.likePattern(text);
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (from != null) {
            sql.append(" AND DATE(r.return_date) >= ?");
            params.add(Date.valueOf(from));
        }
        if (to != null) {
            sql.append(" AND DATE(r.return_date) <= ?");
            params.add(Date.valueOf(to));
        }

        sql.append(" ORDER BY r.return_date DESC, r.id DESC LIMIT ?");
        params.add(limit);

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapReturn(rs));
                }
            }

            for (SaleReturn r : list) {
                loadReturnItems(conn, r);
            }
        }

        return list;
    }

    public List<SaleReturn> returnsForSale(int saleId) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return returnsForSale(conn, saleId);
        }
    }

    /** Same, on an existing connection (so a transaction can read back its own new rows). */
    public List<SaleReturn> returnsForSale(Connection conn, int saleId) throws SQLException {

        List<SaleReturn> list = new ArrayList<>();

        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT r.*, s.receipt_no FROM sale_returns r JOIN sales s ON s.id = r.sale_id "
                        + "WHERE r.sale_id = ? ORDER BY r.id")) {

            ps.setInt(1, saleId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapReturn(rs));
                }
            }
        }

        for (SaleReturn r : list) {
            loadReturnItems(conn, r);
        }

        return list;
    }
}
