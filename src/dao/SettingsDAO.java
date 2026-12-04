package src.dao;

import src.db.DatabaseConnection;

import java.sql.*;

/** Settings shared by every computer using the database (store name for receipts ...). */
public class SettingsDAO {

    public String get(String key, String fallback) {

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT setting_value FROM app_settings WHERE setting_key = ?")) {

            ps.setString(1, key);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getString(1) != null) {
                    return rs.getString(1);
                }
            }

        } catch (SQLException e) {
            System.err.println("Could not read setting " + key);
        }

        return fallback;
    }

    public void set(Connection conn, String key, String value) throws SQLException {

        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO app_settings(setting_key, setting_value) VALUES(?, ?) "
                        + "ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value)")) {
            ps.setString(1, key);
            ps.setString(2, value);
            ps.executeUpdate();
        }
    }
}
