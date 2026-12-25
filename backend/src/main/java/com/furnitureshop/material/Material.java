package com.furnitureshop.material;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.user.User;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "materials")
public class Material {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 100)
    private String brand;

    @Column(nullable = false, length = 255)
    private String specification;

    @Column(nullable = false, length = 30)
    private String unit;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal price;

    @Column(nullable = false, precision = 15, scale = 3)
    private BigDecimal stock;

    @Column(name = "reorder_level", nullable = false, precision = 15, scale = 3)
    private BigDecimal reorderLevel = BigDecimal.ZERO;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @Column(name = "branch_id", insertable = false, updatable = false)
    private Long branchId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by", nullable = false)
    private User updatedBy;

    @Column(name = "created_at", insertable = false,
            updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false,
            updatable = false)
    private LocalDateTime updatedAt;

    @Version
    private Long version;

    protected Material() {
    }

    public Material(
            String name,
            String brand,
            String specification,
            String unit,
            BigDecimal price,
            Branch branch,
            User createdBy
    ) {
        this.name = name;
        this.brand = brand;
        this.specification = specification;
        this.unit = unit;
        this.price = price;
        this.stock = BigDecimal.ZERO;
        this.branch = branch;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }

    public void updateMaterial(
            String name,
            String brand,
            String specification,
            String unit,
            BigDecimal price,
            BigDecimal reorderLevel,
            User updatedBy
    ) {
        if (reorderLevel != null) {
            validateStockValue(reorderLevel);
            if (reorderLevel.signum() < 0) {
                throw new IllegalArgumentException("Reorder level cannot be negative");
            }
        }
        this.name = name;
        this.brand = brand;
        this.specification = specification;
        this.unit = unit;
        this.price = price;
        if (reorderLevel != null) {
            this.reorderLevel = reorderLevel;
        }
        this.updatedBy = updatedBy;
    }

    public void increaseStock(BigDecimal quantity, User updatedBy) {
        validateStockChange(quantity, updatedBy);
        BigDecimal updatedStock = stock.add(quantity);
        validateStockValue(updatedStock);
        this.stock = updatedStock;
        this.updatedBy = updatedBy;
    }

    public void decreaseStock(BigDecimal quantity, User updatedBy) {
        validateStockChange(quantity, updatedBy);
        BigDecimal updatedStock = stock.subtract(quantity);
        if (updatedStock.signum() < 0) {
            throw new IllegalArgumentException("Insufficient stock");
        }
        validateStockValue(updatedStock);
        this.stock = updatedStock;
        this.updatedBy = updatedBy;
    }

    private static void validateStockChange(BigDecimal quantity, User updatedBy) {
        if (quantity == null || quantity.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Stock change quantity must be greater than zero"
            );
        }
        if (updatedBy == null) {
            throw new IllegalArgumentException("Updated by user is required");
        }
        validateStockValue(quantity);
    }

    private static void validateStockValue(BigDecimal value) {
        if (value.scale() > 3 ||
                value.precision() - value.scale() > 12) {
            throw new IllegalArgumentException(
                    "Updated stock exceeds the supported precision or scale"
            );
        }
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getBrand() {
        return brand;
    }

    public String getSpecification() {
        return specification;
    }

    public String getUnit() {
        return unit;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public BigDecimal getStock() {
        return stock;
    }

    public BigDecimal getReorderLevel() {
        return reorderLevel;
    }

    public Branch getBranch() {
        return branch;
    }

    public Long getBranchId() {
        return branchId;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public User getUpdatedBy() {
        return updatedBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }
}