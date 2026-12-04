package src.model;

import java.math.BigDecimal;

/** One line in the shopping cart (before the sale is saved). */
public class CartItem {

    private final int productId;
    private final String name;
    private final String unit;
    private final BigDecimal unitPrice;
    private final int available;
    private int quantity;

    public CartItem(int productId, String name, String unit, BigDecimal unitPrice, int available, int quantity) {
        this.productId = productId;
        this.name = name;
        this.unit = unit;
        this.unitPrice = unitPrice;
        this.available = available;
        this.quantity = quantity;
    }

    public int getProductId() { return productId; }
    public String getName() { return name; }
    public String getUnit() { return unit; }
    public BigDecimal getUnitPrice() { return unitPrice; }

    /** Stock on hand when the item was put in the cart. */
    public int getAvailable() { return available; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public BigDecimal getSubtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, java.math.RoundingMode.HALF_UP);
    }
}
