package src.dao;

import src.db.DatabaseConnection;
import src.model.InventoryLog;
import src.model.User;
import src.security.Session;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class InventoryLogDAO {

    /**
     * Records one stock movement on the caller's connection, so it is saved
     * (or rolled back) together with the stock change itself.
     */
    public void insert(Connection conn, int productId, String productName, String type,
                       int change, int before, int after, String reference, String note)
            throws SQLException {

        User user = Session.user();

        String sql = "INSERT INTO inventory_logs(product_id, product_name, change_type, quantity_change, "
                + "quantity_before, quantity_after, reference, note, user_id, username, created_at) "
                + "VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW())";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);
            ps.setString(2, productName);
            ps.setString(3, type);
            ps.setInt(4, change);
            ps.setInt(5, before);
            ps.setInt(6, after);
            ps.setString(7, reference);
            ps.setString(8, note == null ? null : (note.length() > 255 ? note.substring(0, 255) : note));

            if (user == null) {
                ps.setNull(9, Types.INTEGER);
                ps.setString(10, "system");
            } else {
                ps.setInt(9, user.getId());
                ps.setString(10, user.getUsername());
            }

            ps.executeUpdate();
        }
    }

    public List<InventoryLog> search(String text, String type, LocalDate from, LocalDate to, int limit)
            throws SQLException {

        List<InventoryLog> list = new ArrayList<>();
        List<Object> params = new ArrayList<>();

        StringBuilder sql = new StringBuilder("SELECT * FROM inventory_logs WHERE 1=1");

        if (text != null && !text.trim().isEmpty()) {
            sql.append(" AND (product_name LIKE ? OR reference LIKE ? OR note LIKE ? OR username LIKE ?)");
            String like = ProductDAO.likePattern(text);
            for (int i = 0; i < 4; i++) {
                params.add(like);
            }
        }
        if (type != null && !type.isEmpty()) {
            sql.append(" AND change_type = ?");
            params.add(type);
        }
        if (from != null) {
            sql.append(" AND DATE(created_at) >= ?");
            params.add(Date.valueOf(from));
        }
        if (to != null) {
            sql.append(" AND DATE(created_at) <= ?");
            params.add(Date.valueOf(to));
        }

        sql.append(" ORDER BY id DESC LIMIT ?");
        params.add(limit);

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    InventoryLog l = new InventoryLog();
                    l.setId(rs.getInt("id"));
                    l.setProductId(rs.getInt("product_id"));
                    l.setProductName(rs.getString("product_name"));
                    l.setChangeType(rs.getString("change_type"));
                    l.setQuantityChange(rs.getInt("quantity_change"));
                    l.setQuantityBefore(rs.getInt("quantity_before"));
                    l.setQuantityAfter(rs.getInt("quantity_after"));
                    l.setReference(rs.getString("reference"));
                    l.setNote(rs.getString("note"));
                    l.setUsername(rs.getString("username"));
                    l.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
                    list.add(l);
                }
            }
        }

        return list;
    }
}
