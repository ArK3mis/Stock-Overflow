package src.service;

import src.dao.InventoryLogDAO;
import src.dao.ProductDAO;
import src.dao.SaleDAO;
import src.db.Db;
import src.model.InventoryLog;
import src.model.Product;
import src.model.Sale;
import src.model.SaleItem;
import src.model.SaleReturn;
import src.model.User;
import src.security.Permission;
import src.security.Session;
import src.service.SaleService.PaymentMethod;
import src.util.Money;
import src.util.Validation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.util.*;

/**
 * Records returns and refunds against the ORIGINAL sale.
 * The sale and its receipt are never changed; the return is stored separately
 * and linked to the sale, the refund amounts and (optionally) the stock.
 */
public class ReturnService {

    private final ProductDAO products = new ProductDAO();
    private final SaleDAO sales = new SaleDAO();
    private final InventoryLogDAO inventoryLogs = new InventoryLogDAO();

    /** Only sales made within this many days can be returned or refunded. */
    public static final int RETURN_WINDOW_DAYS = 7;

    /** Quick check for the screen (the real check is repeated inside processReturn). */
    public static boolean isWithinWindow(Sale sale) {
        return sale != null && sale.getSaleDate() != null
                && !sale.getSaleDate().isBefore(java.time.LocalDateTime.now().minusDays(RETURN_WINDOW_DAYS));
    }

    /** Refund for returning "qty" units of a line, using the price actually paid (after discount). */
    public static BigDecimal refundFor(SaleItem item, int qty) {

        BigDecimal remaining = item.getLineTotal().subtract(item.getRefundedAmount());

        if (qty >= item.getReturnableQty()) {
            return remaining;           // last units: pays out the exact remainder (no lost cents)
        }

        BigDecimal part = item.getLineTotal()
                .multiply(BigDecimal.valueOf(qty))
                .divide(BigDecimal.valueOf(item.getQuantity()), 2, RoundingMode.HALF_UP);

        return part.min(remaining);
    }

    /**
     * @param quantities sale item id -> units being returned (zero / missing = not returned)
     * @param restock    true = put the units back into stock; false = damaged / not resellable
     */
    public SaleReturn processReturn(int saleId, Map<Integer, Integer> quantities, String reason,
                                    boolean restock, PaymentMethod refundMethod) {

        Session.require(Permission.RETURN_PROCESS);

        User user = Session.user();

        String error = Validation.text(reason, "Reason", 200, true);
        if (error != null) {
            throw new BusinessException(error);
        }

        if (refundMethod == null) {
            throw new BusinessException("Please choose how the refund is paid.");
        }

        Map<Integer, Integer> wanted = new LinkedHashMap<>();
        for (Map.Entry<Integer, Integer> e : quantities.entrySet()) {
            if (e.getValue() != null && e.getValue() > 0) {
                wanted.put(e.getKey(), e.getValue());
            }
        }

        if (wanted.isEmpty()) {
            throw new BusinessException("Choose at least one item to return.");
        }

        try {
            return Db.transaction(conn -> {

                Sale sale = sales.findById(conn, saleId, true);

                if (sale == null) {
                    throw new BusinessException("The original sale could not be found.");
                }

                if (!sales.isWithinDays(conn, saleId, RETURN_WINDOW_DAYS)) {
                    throw new BusinessException("This sale is older than " + RETURN_WINDOW_DAYS
                            + " days, so it can no longer be returned or refunded.");
                }

                Map<Integer, SaleItem> byId = new HashMap<>();
                for (SaleItem i : sale.getItems()) {
                    byId.put(i.getId(), i);
                }

                // Check everything BEFORE changing anything
                BigDecimal refundTotal = Money.ZERO;
                Map<Integer, BigDecimal> refunds = new LinkedHashMap<>();

                for (Map.Entry<Integer, Integer> e : wanted.entrySet()) {

                    SaleItem item = byId.get(e.getKey());

                    if (item == null) {
                        throw new BusinessException("An item does not belong to this sale.");
                    }
                    if (e.getValue() > item.getReturnableQty()) {
                        throw new BusinessException("Only " + item.getReturnableQty() + " of "
                                + item.getProductName() + " can still be returned.");
                    }

                    BigDecimal refund = refundFor(item, e.getValue());
                    refunds.put(item.getId(), refund);
                    refundTotal = refundTotal.add(refund);
                }

                // Return header
                int returnId;

                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO sale_returns(return_no, sale_id, return_date, user_id, processed_by, "
                                + "reason, refund_method, refund_total) VALUES(?, ?, NOW(), ?, ?, ?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {

                    ps.setString(1, UUID.randomUUID().toString());
                    ps.setInt(2, saleId);
                    ps.setInt(3, user.getId());
                    ps.setString(4, user.getDisplayName());
                    ps.setString(5, reason.trim());
                    ps.setString(6, refundMethod.name());
                    ps.setBigDecimal(7, refundTotal);
                    ps.executeUpdate();

                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        keys.next();
                        returnId = keys.getInt(1);
                    }
                }

                String returnNo;

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE sale_returns SET return_no = CONCAT('RT-', DATE_FORMAT(return_date, '%Y%m%d'), "
                                + "'-', LPAD(id, 5, '0')) WHERE id = ?")) {
                    ps.setInt(1, returnId);
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = conn.prepareStatement("SELECT return_no FROM sale_returns WHERE id = ?")) {
                    ps.setInt(1, returnId);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        returnNo = rs.getString(1);
                    }
                }

                // Each returned line, the original line's counters, and the stock
                for (Map.Entry<Integer, Integer> e : wanted.entrySet()) {

                    SaleItem item = byId.get(e.getKey());
                    int qty = e.getValue();
                    BigDecimal refund = refunds.get(item.getId());

                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO sale_return_items(return_id, sale_item_id, product_id, product_name, "
                                    + "quantity, refund_amount, restocked) VALUES(?, ?, ?, ?, ?, ?, ?)")) {

                        ps.setInt(1, returnId);
                        ps.setInt(2, item.getId());
                        if (item.getProductId() == null) {
                            ps.setNull(3, Types.INTEGER);
                        } else {
                            ps.setInt(3, item.getProductId());
                        }
                        ps.setString(4, item.getProductName());
                        ps.setInt(5, qty);
                        ps.setBigDecimal(6, refund);
                        ps.setInt(7, restock ? 1 : 0);
                        ps.executeUpdate();
                    }

                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE sale_items SET returned_qty = returned_qty + ?, "
                                    + "restocked_qty = restocked_qty + ?, refunded_amount = refunded_amount + ? "
                                    + "WHERE id = ?")) {

                        ps.setInt(1, qty);
                        ps.setInt(2, restock ? qty : 0);
                        ps.setBigDecimal(3, refund);
                        ps.setInt(4, item.getId());
                        ps.executeUpdate();
                    }

                    if (restock && item.getProductId() != null) {

                        Product p = products.getForUpdate(conn, item.getProductId());

                        if (p != null) {

                            try (PreparedStatement ps = conn.prepareStatement(
                                    "UPDATE products SET quantity = quantity + ? WHERE id = ?")) {
                                ps.setInt(1, qty);
                                ps.setInt(2, p.getId());
                                ps.executeUpdate();
                            }

                            inventoryLogs.insert(conn, p.getId(), p.getName(), InventoryLog.RETURN, qty,
                                    p.getQuantity(), p.getQuantity() + qty, returnNo,
                                    "Returned from " + sale.getReceiptNo());
                        }
                    }

                    item.setReturnedQty(item.getReturnedQty() + qty);
                }

                // Sale totals and status
                boolean everythingReturned = true;
                for (SaleItem i : sale.getItems()) {
                    if (i.getReturnableQty() > 0) {
                        everythingReturned = false;
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE sales SET refunded_total = refunded_total + ?, status = ? WHERE id = ?")) {
                    ps.setBigDecimal(1, refundTotal);
                    ps.setString(2, everythingReturned ? Sale.REFUNDED : Sale.PARTIALLY_REFUNDED);
                    ps.setInt(3, saleId);
                    ps.executeUpdate();
                }

                ActivityLogger.log(conn, "RETURN",
                        "Return " + returnNo + " for " + sale.getReceiptNo() + ": refund "
                                + Money.php(refundTotal) + " (" + (restock ? "restocked" : "not restocked")
                                + ") - " + reason.trim());

                List<SaleReturn> all = sales.returnsForSale(conn, saleId);

                for (SaleReturn r : all) {
                    if (r.getId() == returnId) {
                        return r;
                    }
                }

                throw new SQLException("The return could not be read back.");
            });

        } catch (SQLException e) {
            throw BusinessException.database(e);
        }
    }
}
