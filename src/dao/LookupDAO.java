package src.dao;

import src.db.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Categories, brands and suppliers all work the same way (an id and a name),
 * so one class manages them. Only the three known table names are accepted.
 */
public class LookupDAO {

    public enum Kind {
        CATEGORY("categories", "category_id", "Category"),
        BRAND("brands", "brand_id", "Brand"),
        SUPPLIER("suppliers", "supplier_id", "Supplier");

        public final String table;
        public final String productColumn;
        public final String label;

        Kind(String table, String productColumn, String label) {
            this.table = table;
            this.productColumn = productColumn;
            this.label = label;
        }
    }

    public static class Row {
        public int id;
        public String name;
        public String phone;     // suppliers only
        public String email;     // suppliers only
        public int productCount; // active products using this entry
    }

    private final Kind kind;

    public LookupDAO(Kind kind) {
        this.kind = kind;
    }

    public List<Row> findAll() throws SQLException {

        List<Row> list = new ArrayList<>();
        boolean supplier = kind == Kind.SUPPLIER;

        String sql = "SELECT t.id, t.name, "
                + (supplier ? "t.phone, t.email, " : "NULL AS phone, NULL AS email, ")
                + "(SELECT COUNT(*) FROM products p WHERE p." + kind.productColumn
                + " = t.id AND p.archived = 0) AS uses FROM " + kind.table + " t ORDER BY t.name";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            while (rs.next()) {
                Row r = new Row();
                r.id = rs.getInt("id");
                r.name = rs.getString("name");
                r.phone = rs.getString("phone");
                r.email = rs.getString("email");
                r.productCount = rs.getInt("uses");
                list.add(r);
            }
        }

        return list;
    }

    public boolean nameExists(Connection conn, String name, int exceptId) throws SQLException {

        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COUNT(*) FROM " + kind.table + " WHERE LOWER(name) = LOWER(?) AND id <> ?")) {
            ps.setString(1, name);
            ps.setInt(2, exceptId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    public int insert(Connection conn, String name, String phone, String email) throws SQLException {

        boolean supplier = kind == Kind.SUPPLIER;

        String sql = supplier
                ? "INSERT INTO suppliers(name, phone, email) VALUES(?, ?, ?)"
                : "INSERT INTO " + kind.table + "(name) VALUES(?)";

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            if (supplier) {
                ps.setString(2, phone);
                ps.setString(3, email);
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : -1;
            }
        }
    }

    public void update(Connection conn, int id, String name, String phone, String email) throws SQLException {

        boolean supplier = kind == Kind.SUPPLIER;

        String sql = supplier
                ? "UPDATE suppliers SET name = ?, phone = ?, email = ? WHERE id = ?"
                : "UPDATE " + kind.table + " SET name = ? WHERE id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            if (supplier) {
                ps.setString(2, phone);
                ps.setString(3, email);
                ps.setInt(4, id);
            } else {
                ps.setInt(2, id);
            }
            ps.executeUpdate();
        }
    }

    /** Products (including archived ones) that still point at this entry. */
    public int usageCount(Connection conn, int id) throws SQLException {

        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COUNT(*) FROM products WHERE " + kind.productColumn + " = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public void delete(Connection conn, int id) throws SQLException {

        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM " + kind.table + " WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }
}
