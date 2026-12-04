package src.model;

import java.time.LocalDate;

public class Product {
    private int id;
    private String name;
    private int categoryId;
    private int brandId;
    private int supplierId;
    private String unit;
    private double price;
    private int quantity;
    private LocalDate dateAdded;
    private Double costPrice;          // null = cost not known (profit is not calculated)
    private int reorderLevel = 10;     // alert when stock reaches this level
    private boolean archived;

    public Product() {}

    public Product(int id, String name, int categoryId, int brandId, int supplierId,
                   String unit, double price, int quantity, LocalDate dateAdded) {
        this.id = id;
        this.name = name;
        this.categoryId = categoryId;
        this.brandId = brandId;
        this.supplierId = supplierId;
        this.unit = unit;
        this.price = price;
        this.quantity = quantity;
        this.dateAdded = dateAdded;
    }

    // Getters and setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public int getCategoryId() { return categoryId; }
    public void setCategoryId(int categoryId) { this.categoryId = categoryId; }

    public int getBrandId() { return brandId; }
    public void setBrandId(int brandId) { this.brandId = brandId; }

    public int getSupplierId() { return supplierId; }
    public void setSupplierId(int supplierId) { this.supplierId = supplierId; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public LocalDate getDateAdded() { return dateAdded; }
    public void setDateAdded(LocalDate dateAdded) { this.dateAdded = dateAdded; }

    public Double getCostPrice() { return costPrice; }
    public void setCostPrice(Double costPrice) { this.costPrice = costPrice; }

    public int getReorderLevel() { return reorderLevel; }
    public void setReorderLevel(int reorderLevel) { this.reorderLevel = reorderLevel; }

    public boolean isArchived() { return archived; }
    public void setArchived(boolean archived) { this.archived = archived; }

    public boolean isOutOfStock() { return quantity <= 0; }

    public boolean isLowStock() { return quantity > 0 && quantity <= reorderLevel; }

    @Override
    public String toString() {
        return name;
    }
}
