package src.service;

import src.dao.InventoryLogDAO;
import src.dao.ProductDAO;
import src.db.Db;
import src.model.InventoryLog;
import src.model.Product;
import src.security.Permission;
import src.security.Session;
import src.util.Validation;

import java.sql.SQLException;

/** Manual stock changes and reorder levels. */
public class InventoryService {

    public enum Mode {
        STOCK_IN("Stock in (add)"),
        STOCK_OUT("Stock out (remove)"),
        SET_COUNT("Set counted quantity");

        public final String label;

        Mode(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final ProductDAO products = new ProductDAO();
    private final InventoryLogDAO logs = new InventoryLogDAO();

    /**
     * @param quantity amount to add/remove, or the new count for SET_COUNT
     * @param note     reason (required for stock out and counts)
     * @return the new quantity
     */
    public int adjust(int productId, Mode mode, int quantity, String note) {

        Session.require(Permission.STOCK_ADJUST);

        if (quantity < 0 || quantity > ProductService.MAX_QUANTITY || (mode != Mode.SET_COUNT && quantity == 0)) {
            throw new BusinessException("Please enter a valid quantity.");
        }

        String error = Validation.text(note, "Reason", 200, mode != Mode.STOCK_IN);
        if (error != null) {
            throw new BusinessException(error);
        }

        final String cleanNote = note == null ? null : note.trim();

        try {
            return Db.transaction(conn -> {

                Product p = products.getForUpdate(conn, productId);
                if (p == null) {
                    throw new BusinessException("This product no longer exists.");
                }

                int before = p.getQuantity();
                int after;
                String type;

                switch (mode) {
                    case STOCK_IN:
                        after = before + quantity;
                        type = InventoryLog.STOCK_IN;
                        break;
                    case STOCK_OUT:
                        after = before - quantity;
                        type = InventoryLog.STOCK_OUT;
                        break;
                    default:
                        after = quantity;
                        type = InventoryLog.ADJUSTMENT;
                        break;
                }

                if (after < 0) {
                    throw new BusinessException("Only " + before + " in stock. You cannot remove " + quantity + ".");
                }
                if (after > ProductService.MAX_QUANTITY) {
                    throw new BusinessException("Stock cannot be more than " + ProductService.MAX_QUANTITY + ".");
                }

                try (java.sql.PreparedStatement ps = conn.prepareStatement(
                        "UPDATE products SET quantity = ? WHERE id = ?")) {
                    ps.setInt(1, after);
                    ps.setInt(2, productId);
                    ps.executeUpdate();
                }

                logs.insert(conn, productId, p.getName(), type, after - before, before, after, null, cleanNote);

                ActivityLogger.log(conn, "STOCK_ADJUST",
                        mode.label + ": \"" + p.getName() + "\" " + before + " -> " + after
                                + (cleanNote == null || cleanNote.isEmpty() ? "" : " (" + cleanNote + ")"));

                return after;
            });
        } catch (SQLException e) {
            throw BusinessException.database(e);
        }
    }

    public void setReorderLevel(int productId, int level) {

        Session.require(Permission.PRODUCT_EDIT);

        if (level < 0 || level > ProductService.MAX_QUANTITY) {
            throw new BusinessException("Reorder level must be 0 or more.");
        }

        try {
            Db.transaction(conn -> {

                Product p = products.getForUpdate(conn, productId);
                if (p == null) {
                    throw new BusinessException("This product no longer exists.");
                }

                try (java.sql.PreparedStatement ps = conn.prepareStatement(
                        "UPDATE products SET reorder_level = ? WHERE id = ?")) {
                    ps.setInt(1, level);
                    ps.setInt(2, productId);
                    ps.executeUpdate();
                }

                ActivityLogger.log(conn, "REORDER_LEVEL",
                        "Reorder level of \"" + p.getName() + "\": " + p.getReorderLevel() + " -> " + level);

                return null;
            });
        } catch (SQLException e) {
            throw BusinessException.database(e);
        }
    }
}
