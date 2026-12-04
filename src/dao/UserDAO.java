package src.dao;

import src.db.DatabaseConnection;
import src.model.User;
import src.security.Role;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class UserDAO {

    /** What the login check needs (never leaves the service layer). */
    public static class Credentials {
        public int id;
        public String storedPassword;
        public boolean active;
    }

    private static User map(ResultSet rs) throws SQLException {

        User u = new User();
        u.setId(rs.getInt("id"));
        u.setUsername(rs.getString("username"));
        u.setFullName(rs.getString("full_name"));
        u.setRole(Role.fromDb(rs.getString("role")));
        u.setActive(rs.getInt("active") != 0);

        Timestamp last = rs.getTimestamp("last_login");
        u.setLastLogin(last == null ? null : last.toLocalDateTime());

        Timestamp created = rs.getTimestamp("created_at");
        u.setCreatedAt(created == null ? null : created.toLocalDateTime());

        return u;
    }

    public Credentials findCredentials(Connection conn, String username) throws SQLException {

        String sql = "SELECT id, password, active FROM users WHERE username = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Credentials c = new Credentials();
                    c.id = rs.getInt("id");
                    c.storedPassword = rs.getString("password");
                    c.active = rs.getInt("active") != 0;
                    return c;
                }
            }
        }
        return null;
    }

    public User findById(Connection conn, int id) throws SQLException {

        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM users WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public List<User> findAll() {

        List<User> list = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM users ORDER BY username")) {

            while (rs.next()) {
                list.add(map(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return list;
    }

    public boolean usernameExists(Connection conn, String username) throws SQLException {

        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COUNT(*) FROM users WHERE LOWER(username) = LOWER(?)")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    public int insert(Connection conn, String username, String fullName, Role role, String passwordHash)
            throws SQLException {

        String sql = "INSERT INTO users(username, password, full_name, role, active, created_at) "
                + "VALUES(?, ?, ?, ?, 1, NOW())";

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, username);
            ps.setString(2, passwordHash);
            ps.setString(3, fullName);
            ps.setString(4, role.name());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : -1;
            }
        }
    }

    public void updateProfile(Connection conn, int id, String fullName, Role role, boolean active)
            throws SQLException {

        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE users SET full_name = ?, role = ?, active = ? WHERE id = ?")) {
            ps.setString(1, fullName);
            ps.setString(2, role.name());
            ps.setInt(3, active ? 1 : 0);
            ps.setInt(4, id);
            ps.executeUpdate();
        }
    }

    public void updatePassword(Connection conn, int id, String passwordHash) throws SQLException {

        try (PreparedStatement ps = conn.prepareStatement("UPDATE users SET password = ? WHERE id = ?")) {
            ps.setString(1, passwordHash);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    public void touchLastLogin(Connection conn, int id) throws SQLException {

        try (PreparedStatement ps = conn.prepareStatement("UPDATE users SET last_login = NOW() WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    public String getPasswordHash(Connection conn, int id) throws SQLException {

        try (PreparedStatement ps = conn.prepareStatement("SELECT password FROM users WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    /** Active administrators, locking those rows so two admins cannot demote each other at once. */
    public int countActiveAdminsForUpdate(Connection conn) throws SQLException {

        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT id FROM users WHERE role = 'ADMIN' AND active = 1 FOR UPDATE")) {
            int n = 0;
            while (rs.next()) {
                n++;
            }
            return n;
        }
    }

    public static LocalDateTime toLocal(Timestamp t) {
        return t == null ? null : t.toLocalDateTime();
    }
}
