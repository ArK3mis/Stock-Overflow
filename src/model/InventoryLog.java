package src.model;

import java.time.LocalDateTime;

public class InventoryLog {

    public static final String INITIAL = "INITIAL";
    public static final String STOCK_IN = "STOCK_IN";
    public static final String STOCK_OUT = "STOCK_OUT";
    public static final String SALE = "SALE";
    public static final String RETURN = "RETURN";
    public static final String ADJUSTMENT = "ADJUSTMENT";

    private int id;
    private int productId;
    private String productName;
    private String changeType;
    private int quantityChange;
    private int quantityBefore;
    private int quantityAfter;
    private String reference;
    private String note;
    private String username;
    private LocalDateTime createdAt;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getProductId() { return productId; }
    public void setProductId(int productId) { this.productId = productId; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }
    public int getQuantityChange() { return quantityChange; }
    public void setQuantityChange(int quantityChange) { this.quantityChange = quantityChange; }
    public int getQuantityBefore() { return quantityBefore; }
    public void setQuantityBefore(int quantityBefore) { this.quantityBefore = quantityBefore; }
    public int getQuantityAfter() { return quantityAfter; }
    public void setQuantityAfter(int quantityAfter) { this.quantityAfter = quantityAfter; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public static String label(String type) {
        if (type == null) return "";
        switch (type) {
            case INITIAL: return "Opening stock";
            case STOCK_IN: return "Stock in";
            case STOCK_OUT: return "Stock out";
            case SALE: return "Sale";
            case RETURN: return "Return";
            case ADJUSTMENT: return "Adjustment";
            default: return type;
        }
    }
}
