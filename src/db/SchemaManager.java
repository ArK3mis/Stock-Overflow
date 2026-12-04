package src.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Upgrades an existing Stock Overflow database to the current version.
 *
 * It is safe to run on every start:
 *  - only ADDS tables and columns, never drops or rewrites existing data
 *  - checks INFORMATION_SCHEMA first, so nothing is created twice
 *  - existing accounts keep full (ADMIN) access, so nobody gets locked out
 *
 * The database account needs CREATE, ALTER and INDEX permission for the upgrade
 * (and DROP + CREATE if the Backup & Restore screen is used).
 */
public final class SchemaManager {

    private static boolean done = false;

    private SchemaManager() {
    }

    /** Thrown with a message that is safe to show to the user. */
    public static class UpgradeException extends RuntimeException {
        public UpgradeException(String message) {
            super(message);
        }
    }

    /** Runs the upgrade again, e.g. after an older backup was restored. */
    public static synchronized void recheck() {
        done = false;
        ensureSchema();
    }

    public static synchronized void ensureSchema() {

        if (done) {
            return;
        }

        try (Connection conn = DatabaseConnection.getConnection()) {

            upgrade(conn);
            done = true;

        } catch (SQLException e) {

            System.err.println("Database upgrade failed (SQLState=" + e.getSQLState()
                    + "): " + e.getMessage());

            throw new UpgradeException(
                    "The database could not be upgraded.\n"
                            + "Make sure the database account has CREATE and ALTER permission, "
                            + "then try again.");
        }
    }

    // =====================================================
    // UPGRADE STEPS
    // =====================================================

    private static void upgrade(Connection conn) throws SQLException {

        // Tables that take part in transactions must be InnoDB
        ensureInnoDb(conn, "products");
        ensureInnoDb(conn, "users");

        // ---- users: roles and account status ----
        widenPassword(conn);
        addColumn(conn, "users", "full_name", "VARCHAR(100) NULL");
        // Existing accounts are given ADMIN so they keep everything they could do before
        addColumn(conn, "users", "role", "VARCHAR(20) NOT NULL DEFAULT 'ADMIN'");
        addColumn(conn, "users", "active", "SMALLINT NOT NULL DEFAULT 1");
        addColumn(conn, "users", "created_at", "DATETIME NULL");
        addColumn(conn, "users", "last_login", "DATETIME NULL");

        // ---- products: cost, reorder level, archiving ----
        addColumn(conn, "products", "cost_price", "DECIMAL(12,2) NULL");
        addColumn(conn, "products", "reorder_level", "INT NOT NULL DEFAULT 10");
        addColumn(conn, "products", "archived", "SMALLINT NOT NULL DEFAULT 0");
        addColumn(conn, "products", "archived_at", "DATETIME NULL");

        // ---- suppliers: contact details ----
        addColumn(conn, "suppliers", "phone", "VARCHAR(50) NULL");
        addColumn(conn, "suppliers", "email", "VARCHAR(100) NULL");

        // ---- sales ----
        createTable(conn, "sales",
                "CREATE TABLE sales ("
                        + " id INT AUTO_INCREMENT PRIMARY KEY,"
                        + " receipt_no VARCHAR(40) NOT NULL,"
                        + " sale_date DATETIME NOT NULL,"
                        + " user_id INT NULL,"
                        + " cashier_name VARCHAR(100) NOT NULL,"
                        + " subtotal DECIMAL(12,2) NOT NULL,"
                        + " discount_type VARCHAR(10) NOT NULL DEFAULT 'NONE',"
                        + " discount_value DECIMAL(12,2) NOT NULL DEFAULT 0,"
                        + " discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0,"
                        + " total DECIMAL(12,2) NOT NULL,"
                        + " payment_method VARCHAR(30) NOT NULL,"
                        + " payment_reference VARCHAR(100) NULL,"
                        + " amount_tendered DECIMAL(12,2) NOT NULL,"
                        + " change_amount DECIMAL(12,2) NOT NULL DEFAULT 0,"
                        + " refunded_total DECIMAL(12,2) NOT NULL DEFAULT 0,"
                        + " status VARCHAR(20) NOT NULL DEFAULT 'COMPLETED',"
                        + " UNIQUE KEY uq_sales_receipt (receipt_no),"
                        + " KEY idx_sales_date (sale_date),"
                        + " KEY idx_sales_user (user_id)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

        createTable(conn, "sale_items",
                "CREATE TABLE sale_items ("
                        + " id INT AUTO_INCREMENT PRIMARY KEY,"
                        + " sale_id INT NOT NULL,"
                        + " product_id INT NULL,"
                        + " product_name VARCHAR(150) NOT NULL,"
                        + " unit VARCHAR(50) NULL,"
                        + " unit_price DECIMAL(12,2) NOT NULL,"
                        + " unit_cost DECIMAL(12,2) NULL,"
                        + " quantity INT NOT NULL,"
                        + " line_subtotal DECIMAL(12,2) NOT NULL,"
                        + " line_discount DECIMAL(12,2) NOT NULL DEFAULT 0,"
                        + " line_total DECIMAL(12,2) NOT NULL,"
                        + " returned_qty INT NOT NULL DEFAULT 0,"
                        + " restocked_qty INT NOT NULL DEFAULT 0,"
                        + " refunded_amount DECIMAL(12,2) NOT NULL DEFAULT 0,"
                        + " KEY idx_items_sale (sale_id),"
                        + " KEY idx_items_product (product_id),"
                        + " CONSTRAINT fk_items_sale FOREIGN KEY (sale_id) REFERENCES sales(id)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

        // ---- returns / refunds ----
        createTable(conn, "sale_returns",
                "CREATE TABLE sale_returns ("
                        + " id INT AUTO_INCREMENT PRIMARY KEY,"
                        + " return_no VARCHAR(40) NOT NULL,"
                        + " sale_id INT NOT NULL,"
                        + " return_date DATETIME NOT NULL,"
                        + " user_id INT NULL,"
                        + " processed_by VARCHAR(100) NOT NULL,"
                        + " reason VARCHAR(255) NOT NULL,"
                        + " refund_method VARCHAR(30) NOT NULL,"
                        + " refund_total DECIMAL(12,2) NOT NULL,"
                        + " UNIQUE KEY uq_returns_no (return_no),"
                        + " KEY idx_returns_sale (sale_id),"
                        + " CONSTRAINT fk_returns_sale FOREIGN KEY (sale_id) REFERENCES sales(id)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

        createTable(conn, "sale_return_items",
                "CREATE TABLE sale_return_items ("
                        + " id INT AUTO_INCREMENT PRIMARY KEY,"
                        + " return_id INT NOT NULL,"
                        + " sale_item_id INT NOT NULL,"
                        + " product_id INT NULL,"
                        + " product_name VARCHAR(150) NOT NULL,"
                        + " quantity INT NOT NULL,"
                        + " refund_amount DECIMAL(12,2) NOT NULL,"
                        + " restocked SMALLINT NOT NULL DEFAULT 1,"
                        + " KEY idx_ritems_return (return_id),"
                        + " CONSTRAINT fk_ritems_return FOREIGN KEY (return_id) REFERENCES sale_returns(id),"
                        + " CONSTRAINT fk_ritems_item FOREIGN KEY (sale_item_id) REFERENCES sale_items(id)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

        // ---- inventory logs ----
        boolean newInventoryLogs = createTable(conn, "inventory_logs",
                "CREATE TABLE inventory_logs ("
                        + " id INT AUTO_INCREMENT PRIMARY KEY,"
                        + " product_id INT NOT NULL,"
                        + " product_name VARCHAR(150) NOT NULL,"
                        + " change_type VARCHAR(20) NOT NULL,"
                        + " quantity_change INT NOT NULL,"
                        + " quantity_before INT NOT NULL,"
                        + " quantity_after INT NOT NULL,"
                        + " reference VARCHAR(60) NULL,"
                        + " note VARCHAR(255) NULL,"
                        + " user_id INT NULL,"
                        + " username VARCHAR(100) NULL,"
                        + " created_at DATETIME NOT NULL,"
                        + " KEY idx_invlog_product (product_id),"
                        + " KEY idx_invlog_date (created_at)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

        if (newInventoryLogs) {
            // Start the history with the stock that already exists, so every count has a source
            try (Statement st = conn.createStatement()) {
                st.executeUpdate(
                        "INSERT INTO inventory_logs(product_id, product_name, change_type, quantity_change, "
                                + "quantity_before, quantity_after, note, username, created_at) "
                                + "SELECT id, name, 'INITIAL', quantity, 0, quantity, "
                                + "'Opening stock when inventory logging was enabled', 'system', NOW() "
                                + "FROM products");
            }
        }

        // ---- activity logs ----
        createTable(conn, "activity_logs",
                "CREATE TABLE activity_logs ("
                        + " id BIGINT AUTO_INCREMENT PRIMARY KEY,"
                        + " user_id INT NULL,"
                        + " username VARCHAR(100) NULL,"
                        + " action VARCHAR(40) NOT NULL,"
                        + " details VARCHAR(500) NULL,"
                        + " created_at DATETIME NOT NULL,"
                        + " KEY idx_activity_date (created_at),"
                        + " KEY idx_activity_action (action)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

        // ---- shared settings (store name for receipts ...) ----
        createTable(conn, "app_settings",
                "CREATE TABLE app_settings ("
                        + " setting_key VARCHAR(60) NOT NULL PRIMARY KEY,"
                        + " setting_value VARCHAR(500) NULL"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    }

    // =====================================================
    // HELPERS
    // =====================================================

    private static boolean tableExists(Connection conn, String table) throws SQLException {

        String sql = "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, table);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private static boolean columnExists(Connection conn, String table, String column) throws SQLException {

        String sql = "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, table);
            ps.setString(2, column);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    /** @return true when the table was created now. */
    private static boolean createTable(Connection conn, String table, String ddl) throws SQLException {

        if (tableExists(conn, table)) {
            return false;
        }

        try (Statement st = conn.createStatement()) {
            st.executeUpdate(ddl);
        }

        return true;
    }

    private static void addColumn(Connection conn, String table, String column, String definition)
            throws SQLException {

        if (!tableExists(conn, table) || columnExists(conn, table, column)) {
            return;
        }

        // table/column/definition are constants in this class, never user input
        try (Statement st = conn.createStatement()) {
            st.executeUpdate("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        }
    }

    private static void ensureInnoDb(Connection conn, String table) throws SQLException {

        String sql = "SELECT ENGINE FROM INFORMATION_SCHEMA.TABLES "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, table);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next() && !"InnoDB".equalsIgnoreCase(rs.getString(1))) {
                    try (Statement st = conn.createStatement()) {
                        st.executeUpdate("ALTER TABLE " + table + " ENGINE=InnoDB");
                    }
                }
            }
        }
    }

    /** Password hashes are ~90 characters; older tables may only have room for fewer. */
    private static void widenPassword(Connection conn) throws SQLException {

        String sql = "SELECT CHARACTER_MAXIMUM_LENGTH FROM INFORMATION_SCHEMA.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users' AND COLUMN_NAME = 'password'";

        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {

            if (rs.next()) {
                long length = rs.getLong(1);
                if (!rs.wasNull() && length < 255) {
                    try (Statement alter = conn.createStatement()) {
                        alter.executeUpdate("ALTER TABLE users MODIFY password VARCHAR(255) NOT NULL");
                    }
                }
            }
        }
    }
}
