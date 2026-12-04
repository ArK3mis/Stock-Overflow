package src.dao;

import src.db.DatabaseConnection;
import src.model.ActivityLog;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class ActivityLogDAO {

    /** Writes one row on an existing connection (so it joins the caller's transaction). */
    public void insert(Connection conn, Integer userId, String username, String action, String details)
            throws SQLException {

        String sql = "INSERT INTO activity_logs(user_id, username, action, details, created_at) "
                + "VALUES(?, ?, ?, ?, NOW())";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            if (userId == null) {
                ps.setNull(1, Types.INTEGER);
            } else {
                ps.setInt(1, userId);
            }

            ps.setString(2, cut(username, 100));
            ps.setString(3, cut(action, 40));
            ps.setString(4, cut(details, 500));
            ps.executeUpdate();
        }
    }

    public List<ActivityLog> search(String text, String action, LocalDate from, LocalDate to, int limit)
            throws SQLException {

        List<ActivityLog> list = new ArrayList<>();
        List<Object> params = new ArrayList<>();

        StringBuilder sql = new StringBuilder(
                "SELECT id, username, action, details, created_at FROM activity_logs WHERE 1=1");

        if (text != null && !text.trim().isEmpty()) {
            sql.append(" AND (username LIKE ? OR details LIKE ?)");
            String like = ProductDAO.likePattern(text);
            params.add(like);
            params.add(like);
        }
        if (action != null && !action.isEmpty()) {
            sql.append(" AND action = ?");
            params.add(action);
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
                    ActivityLog a = new ActivityLog();
                    a.setId(rs.getLong("id"));
                    a.setUsername(rs.getString("username"));
                    a.setAction(rs.getString("action"));
                    a.setDetails(rs.getString("details"));
                    a.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
                    list.add(a);
                }
            }
        }

        return list;
    }

    public List<String> distinctActions() throws SQLException {

        List<String> list = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT DISTINCT action FROM activity_logs ORDER BY action")) {
            while (rs.next()) {
                list.add(rs.getString(1));
            }
        }

        return list;
    }

    private static String cut(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
