package src.service;

import src.dao.InventoryLogDAO;
import src.dao.ProductDAO;
import src.db.Db;
import src.model.InventoryLog;
import src.model.Product;
import src.security.Permission;
import src.security.Session;
import src.util.Money;
import src.util.Validation;

import java.math.BigDecimal;
import java.sql.SQLException;

/**
 * Add / edit / archive products. Every change is saved together with its
 * inventory log and activity log in one transaction.
 */
public class ProductService {

    public static final int MAX_NAME = 100;
    public static final int MAX_UNIT = 30;
    public static final int MAX_QUANTITY = 1_000_000;

    private final ProductDAO products = new ProductDAO();
    private final InventoryLogDAO inventoryLogs = new InventoryLogDAO();

    private void validate(Product p) {

        String error = Validation.text(p.getName(), "Product name", MAX_NAME, true);
        if (error == null) error = Validation.text(p.getUnit(), "Unit", MAX_UNIT, true);
        if (error != null) {
            throw new BusinessException(error);
        }

        if (p.getCategoryId() <= 0 || p.getBrandId() <= 0 || p.getSupplierId() <= 0) {
            throw new BusinessException("Please choose a category, brand and supplier.");
        }
        if (p.getPrice() <= 0 || p.getPrice() > Money.MAX_AMOUNT.doubleValue()) {
            throw new BusinessException("Price must be greater than 0.");
        }
        if (p.getQuantity() < 0 || p.getQuantity() > MAX_QUANTITY) {
            throw new BusinessException("Quantity must be between 0 and " + MAX_QUANTITY + ".");
        }
        if (p.getCostPrice() != null && (p.getCostPrice() < 0 || p.getCostPrice() > Money.MAX_AMOUNT.doubleValue())) {
            throw new BusinessException("Cost price must be 0 or more.");
        }
        if (p.getReorderLevel() < 0 || p.getReorderLevel() > MAX_QUANTITY) {
            throw new BusinessException("Reorder level must be 0 or more.");
        }
        if (p.getDateAdded() == null) {
            throw new BusinessException("Date added is required.");
        }

        p.setName(p.getName().trim());
        p.setUnit(p.getUnit().trim());
    }

    public int addProduct(Product p) {

        Session.require(Permission.PRODUCT_EDIT);
        validate(p);

        try {
            return Db.transaction(conn -> {

                if (products.duplicateExists(conn, p.getName(), p.getBrandId(), 0)) {
                    throw new BusinessException("This product (same name and brand) already exists.");
                }

                int id = products.insert(conn, p);

                if (p.getQuantity() > 0) {
                    inventoryLogs.insert(conn, id, p.getName(), InventoryLog.INITIAL,
                            p.getQuantity(), 0, p.getQuantity(), null, "Stock when the product was added");
                }

                ActivityLogger.log(conn, "PRODUCT_ADD",
                        "Added product #" + id + " \"" + p.getName() + "\" (price "
                                + Money.php(Money.of(p.getPrice())) + ", stock " + p.getQuantity() + ")");

                return id;
            });
        } catch (SQLException e) {
            throw BusinessException.database(e);
        }
    }

    public void updateProduct(Product p) {

        Session.require(Permission.PRODUCT_EDIT);
        validate(p);

        try {
            Db.transaction(conn -> {

                Product old = products.getForUpdate(conn, p.getId());
                if (old == null) {
                    throw new BusinessException("This product no longer exists.");
                }

                if (products.duplicateExists(conn, p.getName(), p.getBrandId(), p.getId())) {
                    throw new BusinessException("Another product with the same name and brand already exists.");
                }

                products.update(conn, p);

                StringBuilder changes = new StringBuilder();

                if (!old.getName().equals(p.getName())) {
                    changes.append("name \"").append(old.getName()).append("\" -> \"").append(p.getName()).append("\"; ");
                }
                if (Money.of(old.getPrice()).compareTo(Money.of(p.getPrice())) != 0) {
                    changes.append("price ").append(Money.plain(Money.of(old.getPrice())))
                            .append(" -> ").append(Money.plain(Money.of(p.getPrice()))).append("; ");
                }

                if (old.getQuantity() != p.getQuantity()) {
                    inventoryLogs.insert(conn, p.getId(), p.getName(), InventoryLog.ADJUSTMENT,
                            p.getQuantity() - old.getQuantity(), old.getQuantity(), p.getQuantity(),
                            null, "Quantity edited in the product form");
                    changes.append("stock ").append(old.getQuantity()).append(" -> ").append(p.getQuantity()).append("; ");
                }

                ActivityLogger.log(conn, "PRODUCT_UPDATE",
                        "Updated product #" + p.getId() + " \"" + p.getName() + "\""
                                + (changes.length() > 0 ? ": " + changes : ""));

                return null;
            });
        } catch (SQLException e) {
            throw BusinessException.database(e);
        }
    }

    /** Hides the product from sales and lists. History and old receipts are kept. */
    public void archiveProduct(int id) {
        setArchived(id, true);
    }

    public void restoreProduct(int id) {
        setArchived(id, false);
    }

    private void setArchived(int id, boolean archived) {

        Session.require(Permission.PRODUCT_EDIT);

        try {
            Db.transaction(conn -> {

                Product p = products.getForUpdate(conn, id);
                if (p == null) {
                    throw new BusinessException("This product no longer exists.");
                }

                if (!archived && products.duplicateExists(conn, p.getName(), p.getBrandId(), id)) {
                    throw new BusinessException("An active product with the same name and brand already exists.");
                }

                products.setArchived(conn, id, archived);

                ActivityLogger.log(conn, archived ? "PRODUCT_ARCHIVE" : "PRODUCT_RESTORE",
                        (archived ? "Archived" : "Restored") + " product #" + id + " \"" + p.getName() + "\"");

                return null;
            });
        } catch (SQLException e) {
            throw BusinessException.database(e);
        }
    }

    /** Whole-peso helper for screens. */
    public static BigDecimal price(Product p) {
        return Money.of(p.getPrice());
    }
}
