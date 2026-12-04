package src.service;

import src.dao.InventoryLogDAO;
import src.dao.ProductDAO;
import src.dao.SaleDAO;
import src.db.Db;
import src.model.CartItem;
import src.model.InventoryLog;
import src.model.Product;
import src.model.Sale;
import src.model.User;
import src.security.Permission;
import src.security.Session;
import src.util.Money;
import src.util.Validation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.util.*;

/**
 * Completes a sale as ONE database transaction:
 *   sale header + each purchased product + stock deduction + inventory log + activity log.
 * If anything fails (not enough stock, price changed, database error) nothing is saved.
 */
public class SaleService {

    public enum DiscountType {
        NONE("No discount"),
        PERCENT("Percent (%)"),
        FIXED("Fixed amount");

        public final String label;

        DiscountType(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum PaymentMethod {
        CASH("Cash"),
        GCASH("GCash"),
        MAYA("Maya"),
        CARD("Credit / Debit Card"),
        BANK_TRANSFER("Bank Transfer");

        public final String label;

        PaymentMethod(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }

        public static PaymentMethod fromDb(String value) {
            try {
                return valueOf(value);
            } catch (RuntimeException e) {
                return CASH;
            }
        }
    }

    public static class Totals {
        public BigDecimal subtotal = Money.ZERO;
        public BigDecimal discount = Money.ZERO;
        public BigDecimal total = Money.ZERO;
    }

    public static class Result {
        public Sale sale;
        public List<String> stockWarnings = new ArrayList<>();
    }

    private final ProductDAO products = new ProductDAO();
    private final SaleDAO sales = new SaleDAO();
    private final InventoryLogDAO inventoryLogs = new InventoryLogDAO();

    // =====================================================
    // TOTALS (also used by the screen for the live preview)
    // =====================================================

    /** @throws BusinessException when the discount is not valid */
    public static Totals computeTotals(List<CartItem> cart, DiscountType type, BigDecimal value) {

        Totals t = new Totals();

        for (CartItem item : cart) {
            t.subtotal = t.subtotal.add(item.getSubtotal());
        }

        t.discount = discountAmount(t.subtotal, type, value);
        t.total = t.subtotal.subtract(t.discount);

        return t;
    }

    private static BigDecimal discountAmount(BigDecimal subtotal, DiscountType type, BigDecimal value) {

        if (type == null || type == DiscountType.NONE) {
            return Money.ZERO;
        }

        if (value == null || value.signum() < 0) {
            throw new BusinessException("Enter a valid discount.");
        }

        if (type == DiscountType.PERCENT) {
            if (value.compareTo(new BigDecimal("100")) > 0) {
                throw new BusinessException("A percent discount cannot be more than 100%.");
            }
            return subtotal.multiply(value).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        }

        if (value.compareTo(subtotal) > 0) {
            throw new BusinessException("The discount cannot be more than the subtotal.");
        }

        return Money.round(value);
    }

    /** Splits the discount over the lines in proportion to their amounts (cents add up exactly). */
    private static List<BigDecimal> allocate(List<BigDecimal> lineSubtotals, BigDecimal subtotal, BigDecimal discount) {

        List<BigDecimal> result = new ArrayList<>();
        BigDecimal used = Money.ZERO;

        for (int i = 0; i < lineSubtotals.size(); i++) {

            BigDecimal share;

            if (i == lineSubtotals.size() - 1) {
                share = discount.subtract(used);
            } else if (subtotal.signum() == 0) {
                share = Money.ZERO;
            } else {
                share = discount.multiply(lineSubtotals.get(i)).divide(subtotal, 2, RoundingMode.HALF_UP);
            }

            used = used.add(share);
            result.add(share);
        }

        return result;
    }

    // =====================================================
    // COMPLETE SALE
    // =====================================================

    public Result completeSale(List<CartItem> cart, DiscountType discountType, BigDecimal discountValue,
                               PaymentMethod method, String paymentReference, BigDecimal tendered) {

        Session.require(Permission.SALE_CREATE);

        User user = Session.user();

        if (cart == null || cart.isEmpty()) {
            throw new BusinessException("The cart is empty.");
        }

        DiscountType dType = discountType == null ? DiscountType.NONE : discountType;

        if (dType != DiscountType.NONE) {
            Session.require(Permission.SALE_DISCOUNT);
        }

        if (method == null) {
            throw new BusinessException("Please choose a payment method.");
        }

        String refError = Validation.text(paymentReference, "Payment reference", 100, false);
        if (refError != null) {
            throw new BusinessException(refError);
        }

        // Merge duplicate lines of the same product and check quantities
        Map<Integer, CartItem> merged = new TreeMap<>();   // sorted by id -> same lock order every time

        for (CartItem c : cart) {

            if (c.getQuantity() < 1 || c.getQuantity() > ProductService.MAX_QUANTITY) {
                throw new BusinessException("Please enter a valid quantity for " + c.getName() + ".");
            }

            CartItem existing = merged.get(c.getProductId());

            if (existing == null) {
                merged.put(c.getProductId(),
                        new CartItem(c.getProductId(), c.getName(), c.getUnit(), c.getUnitPrice(),
                                c.getAvailable(), c.getQuantity()));
            } else {
                existing.setQuantity(existing.getQuantity() + c.getQuantity());
            }
        }

        final List<CartItem> lines = new ArrayList<>(merged.values());

        Totals totals = computeTotals(lines, dType, discountValue);

        BigDecimal paid = tendered == null ? Money.ZERO : Money.round(tendered);

        if (method == PaymentMethod.CASH) {
            if (paid.compareTo(totals.total) < 0) {
                throw new BusinessException("The cash received is less than the total.");
            }
        } else {
            paid = totals.total;
        }

        final BigDecimal amountPaid = paid;
        final BigDecimal change = paid.subtract(totals.total);
        final String reference = paymentReference == null || paymentReference.trim().isEmpty()
                ? null : paymentReference.trim();

        try {
            return Db.transaction(conn -> {

                Result result = new Result();
                List<BigDecimal> lineSubtotals = new ArrayList<>();
                List<Product> locked = new ArrayList<>();

                // 1. Lock every product and check price and stock with the REAL database values
                for (CartItem c : lines) {

                    Product p = products.getForUpdate(conn, c.getProductId());

                    if (p == null || p.isArchived()) {
                        throw new BusinessException(c.getName() + " is no longer available for sale.");
                    }

                    if (Money.of(p.getPrice()).compareTo(c.getUnitPrice()) != 0) {
                        throw new BusinessException("The price of " + p.getName() + " changed to "
                                + Money.format(Money.of(p.getPrice())) + ". Please review the cart.");
                    }

                    if (c.getQuantity() > p.getQuantity()) {
                        throw new BusinessException("Not enough stock for " + p.getName() + ". Only "
                                + p.getQuantity() + " left.");
                    }

                    locked.add(p);
                    lineSubtotals.add(c.getSubtotal());
                }

                // 2. Sale header (temporary receipt number, replaced below)
                int saleId;

                String insertSale = "INSERT INTO sales(receipt_no, sale_date, user_id, cashier_name, subtotal, "
                        + "discount_type, discount_value, discount_amount, total, payment_method, "
                        + "payment_reference, amount_tendered, change_amount, status) "
                        + "VALUES(?, NOW(), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'COMPLETED')";

                try (PreparedStatement ps = conn.prepareStatement(insertSale, Statement.RETURN_GENERATED_KEYS)) {

                    ps.setString(1, UUID.randomUUID().toString());
                    ps.setInt(2, user.getId());
                    ps.setString(3, user.getDisplayName());
                    ps.setBigDecimal(4, totals.subtotal);
                    ps.setString(5, dType.name());
                    ps.setBigDecimal(6, dType == DiscountType.NONE ? Money.ZERO : Money.round(discountValue));
                    ps.setBigDecimal(7, totals.discount);
                    ps.setBigDecimal(8, totals.total);
                    ps.setString(9, method.name());
                    ps.setString(10, reference);
                    ps.setBigDecimal(11, amountPaid);
                    ps.setBigDecimal(12, change);
                    ps.executeUpdate();

                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        keys.next();
                        saleId = keys.getInt(1);
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE sales SET receipt_no = CONCAT('SO-', DATE_FORMAT(sale_date, '%Y%m%d'), '-', "
                                + "LPAD(id, 5, '0')) WHERE id = ?")) {
                    ps.setInt(1, saleId);
                    ps.executeUpdate();
                }

                // 3. One row per purchased product (name, price and cost are copied)
                List<BigDecimal> lineDiscounts = allocate(lineSubtotals, totals.subtotal, totals.discount);

                String insertItem = "INSERT INTO sale_items(sale_id, product_id, product_name, unit, unit_price, "
                        + "unit_cost, quantity, line_subtotal, line_discount, line_total) "
                        + "VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

                try (PreparedStatement ps = conn.prepareStatement(insertItem)) {

                    for (int i = 0; i < lines.size(); i++) {

                        CartItem c = lines.get(i);
                        Product p = locked.get(i);

                        BigDecimal lineSub = lineSubtotals.get(i);
                        BigDecimal lineDisc = lineDiscounts.get(i);

                        ps.setInt(1, saleId);
                        ps.setInt(2, p.getId());
                        ps.setString(3, p.getName());
                        ps.setString(4, p.getUnit());
                        ps.setBigDecimal(5, c.getUnitPrice());

                        if (p.getCostPrice() == null) {
                            ps.setNull(6, Types.DECIMAL);
                        } else {
                            ps.setBigDecimal(6, Money.of(p.getCostPrice()));
                        }

                        ps.setInt(7, c.getQuantity());
                        ps.setBigDecimal(8, lineSub);
                        ps.setBigDecimal(9, lineDisc);
                        ps.setBigDecimal(10, lineSub.subtract(lineDisc));
                        ps.addBatch();
                    }

                    ps.executeBatch();
                }

                // 4. Deduct stock (the WHERE clause is a second safety net) and log it
                String receiptNo;
                try (PreparedStatement ps = conn.prepareStatement("SELECT receipt_no FROM sales WHERE id = ?")) {
                    ps.setInt(1, saleId);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        receiptNo = rs.getString(1);
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE products SET quantity = quantity - ? WHERE id = ? AND quantity >= ?")) {

                    for (int i = 0; i < lines.size(); i++) {

                        CartItem c = lines.get(i);
                        Product p = locked.get(i);

                        ps.setInt(1, c.getQuantity());
                        ps.setInt(2, p.getId());
                        ps.setInt(3, c.getQuantity());

                        if (ps.executeUpdate() != 1) {
                            throw new BusinessException("Not enough stock for " + p.getName() + ".");
                        }

                        int after = p.getQuantity() - c.getQuantity();

                        inventoryLogs.insert(conn, p.getId(), p.getName(), InventoryLog.SALE,
                                -c.getQuantity(), p.getQuantity(), after, receiptNo, "Sold");

                        if (after <= 0) {
                            result.stockWarnings.add(p.getName() + " is now out of stock.");
                        } else if (after <= p.getReorderLevel()) {
                            result.stockWarnings.add(p.getName() + " is running low (" + after + " left).");
                        }
                    }
                }

                ActivityLogger.log(conn, "SALE_COMPLETE",
                        "Sale " + receiptNo + ": " + lines.size() + " item(s), total "
                                + Money.php(totals.total) + " via " + method.label);

                result.sale = sales.findById(conn, saleId, false);

                return result;
            });

        } catch (SQLException e) {
            throw BusinessException.database(e);
        }
    }
}
