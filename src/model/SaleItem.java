package src.model;

import java.math.BigDecimal;

/** A purchased product. Name, price and cost are copies taken at the time of sale. */
public class SaleItem {

    private int id;
    private int saleId;
    private Integer productId;
    private String productName;
    private String unit;
    private BigDecimal unitPrice;
    private BigDecimal unitCost;          // null when the cost was unknown
    private int quantity;
    private BigDecimal lineSubtotal;
    private BigDecimal lineDiscount;
    private BigDecimal lineTotal;
    private int returnedQty;
    private int restockedQty;
    private BigDecimal refundedAmount = BigDecimal.ZERO;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getSaleId() { return saleId; }
    public void setSaleId(int saleId) { this.saleId = saleId; }
    public Integer getProductId() { return productId; }
    public void setProductId(Integer productId) { this.productId = productId; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public BigDecimal getLineSubtotal() { return lineSubtotal; }
    public void setLineSubtotal(BigDecimal lineSubtotal) { this.lineSubtotal = lineSubtotal; }
    public BigDecimal getLineDiscount() { return lineDiscount; }
    public void setLineDiscount(BigDecimal lineDiscount) { this.lineDiscount = lineDiscount; }
    public BigDecimal getLineTotal() { return lineTotal; }
    public void setLineTotal(BigDecimal lineTotal) { this.lineTotal = lineTotal; }
    public int getReturnedQty() { return returnedQty; }
    public void setReturnedQty(int returnedQty) { this.returnedQty = returnedQty; }
    public int getRestockedQty() { return restockedQty; }
    public void setRestockedQty(int restockedQty) { this.restockedQty = restockedQty; }
    public BigDecimal getRefundedAmount() { return refundedAmount; }
    public void setRefundedAmount(BigDecimal refundedAmount) { this.refundedAmount = refundedAmount; }

    /** How many units can still be returned. */
    public int getReturnableQty() {
        return quantity - returnedQty;
    }
}
