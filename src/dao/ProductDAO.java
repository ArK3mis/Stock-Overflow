package src.dao;

import src.model.Product;
import src.db.DatabaseConnection;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JOptionPane;

/**
 * Reads products. Writing (add / update / archive) goes through ProductService,
 * because every stock change must also be logged inside the same transaction.
 * Archived products are hidden from normal lists but stay in the database,
 * so old sales and logs always keep a valid product.
 */
public class ProductDAO {

    private static final String SELECT_ALL = "SELECT * FROM products";

    // =====================================================
    // MAPPING
    // =====================================================

    public static Product map(ResultSet rs) throws SQLException {

        Product p = new Product();
        p.setId(rs.getInt("id"));
        p.setName(rs.getString("name"));
        p.setCategoryId(rs.getInt("category_id"));
        p.setBrandId(rs.getInt("brand_id"));
        p.setSupplierId(rs.getInt("supplier_id"));
        p.setUnit(rs.getString("unit"));
        p.setPrice(rs.getDouble("price"));
        p.setQuantity(rs.getInt("quantity"));

        Date dateAdded = rs.getDate("date_added");
        p.setDateAdded(dateAdded != null ? dateAdded.toLocalDate() : null);

        BigDecimal cost = rs.getBigDecimal("cost_price");
        p.setCostPrice(cost == null ? null : cost.doubleValue());
        p.setReorderLevel(rs.getInt("reorder_level"));
        p.setArchived(rs.getInt("archived") != 0);

        return p;
    }

    // =====================================================
    // QUERIES
    // =====================================================

    /** Active (not archived) products. */
    public List<Product> getAllProducts() {
        return getProducts(false);
    }

    public List<Product> getArchivedProducts() {
        return getProducts(true);
    }

    public List<Product> getProducts(boolean archived) {

        List<Product> list = new ArrayList<>();
        String sql = SELECT_ALL + " WHERE archived = ? ORDER BY id";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, archived ? 1 : 0);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return list;
    }

    /** Finds a product even if it is archived (old sales still point to it). */
    public Product getProductById(int id) {

        String sql = SELECT_ALL + " WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return map(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    public List<Product> searchProducts(String keyword) {
        return searchProducts(keyword, false);
    }

    /** Search by product, category, brand, supplier or unit. */
    public List<Product> searchProducts(String keyword, boolean archived) {

        List<Product> list = new ArrayList<>();

        String sql = "SELECT DISTINCT p.* "
                + "FROM products p "
                + "LEFT JOIN categories c ON p.category_id = c.id "
                + "LEFT JOIN brands b ON p.brand_id = b.id "
                + "LEFT JOIN suppliers s ON p.supplier_id = s.id "
                + "WHERE p.archived = ? AND ("
                + "p.name LIKE ? OR c.name LIKE ? OR b.name LIKE ? OR s.name LIKE ? OR p.unit LIKE ?) "
                + "ORDER BY p.id";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            String like = likePattern(keyword);

            ps.setInt(1, archived ? 1 : 0);
            for (int i = 2; i <= 6; i++) {
                ps.setString(i, like);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(
                    null,
                    "Unable to search products. Please try again.",
                    "Database Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }

        return list;
    }

    /** Active products at or below their reorder level (out of stock first). */
    public List<Product> getStockAlerts() {

        List<Product> list = new ArrayList<>();
        String sql = SELECT_ALL + " WHERE archived = 0 AND quantity <= reorder_level "
                + "ORDER BY quantity ASC, name ASC";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            while (rs.next()) {
                list.add(map(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return list;
    }

    /** True when another active product already has the same name and brand (ignoring one id). */
    public boolean duplicateExists(Connection conn, String name, int brandId, int exceptId) throws SQLException {

        String sql = "SELECT COUNT(*) FROM products WHERE LOWER(name) = LOWER(?) AND brand_id = ? "
                + "AND id <> ? AND archived = 0";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setInt(2, brandId);
            ps.setInt(3, exceptId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    // =====================================================
    // WRITES USED INSIDE TRANSACTIONS (called by ProductService)
    // =====================================================

    /** @return the new product id */
    public int insert(Connection conn, Product p) throws SQLException {

        String sql = "INSERT INTO products(name, category_id, brand_id, supplier_id, unit, price, quantity, "
                + "date_added, cost_price, reorder_level) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            bind(ps, p);
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }

        throw new SQLException("No product id was returned.");
    }

    public boolean update(Connection conn, Product p) throws SQLException {

        String sql = "UPDATE products SET name=?, category_id=?, brand_id=?, supplier_id=?, unit=?, price=?, "
                + "quantity=?, date_added=?, cost_price=?, reorder_level=? WHERE id=?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, p);
            ps.setInt(11, p.getId());
            return ps.executeUpdate() > 0;
        }
    }

    public boolean setArchived(Connection conn, int id, boolean archived) throws SQLException {

        String sql = "UPDATE products SET archived = ?, archived_at = "
                + (archived ? "NOW()" : "NULL") + " WHERE id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, archived ? 1 : 0);
            ps.setInt(2, id);
            return ps.executeUpdate() > 0;
        }
    }

    /** Locks the row for the rest of the transaction and returns it. */
    public Product getForUpdate(Connection conn, int id) throws SQLException {

        try (PreparedStatement ps = conn.prepareStatement(SELECT_ALL + " WHERE id = ? FOR UPDATE")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    private void bind(PreparedStatement ps, Product p) throws SQLException {

        ps.setString(1, p.getName());
        ps.setInt(2, p.getCategoryId());
        ps.setInt(3, p.getBrandId());
        ps.setInt(4, p.getSupplierId());
        ps.setString(5, p.getUnit());
        ps.setDouble(6, p.getPrice());
        ps.setInt(7, p.getQuantity());
        ps.setDate(8, Date.valueOf(p.getDateAdded()));

        if (p.getCostPrice() == null) {
            ps.setNull(9, Types.DECIMAL);
        } else {
            ps.setBigDecimal(9, BigDecimal.valueOf(p.getCostPrice()).setScale(2, java.math.RoundingMode.HALF_UP));
        }

        ps.setInt(10, p.getReorderLevel());
    }

    /** Escapes LIKE wildcards so "%" and "_" are searched literally. */
    public static String likePattern(String keyword) {

        String escaped = (keyword == null ? "" : keyword.trim())
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");

        return "%" + escaped + "%";
    }
}
