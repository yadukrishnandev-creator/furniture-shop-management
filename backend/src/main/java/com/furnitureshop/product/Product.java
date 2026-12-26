package com.furnitureshop.product;

import com.furnitureshop.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String sku;

    @Column(nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ProductCategory category;

    @Column(nullable = false, length = 1000)
    private String description;

    @Column(name = "cost_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal costPrice;

    @Column(name = "selling_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal sellingPrice;

    @Column(name = "image_url", length = 2048)
    private String imageUrl;

    @Column(length = 255)
    private String material;

    @Column(length = 255)
    private String dimensions;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by", nullable = false)
    private User updatedBy;

    @Version
    @Column(nullable = false)
    private Long version;

    protected Product() {
    }

    public Product(
            String sku,
            String name,
            ProductCategory category,
            String description,
            BigDecimal costPrice,
            BigDecimal sellingPrice,
            String imageUrl,
            String material,
            String dimensions,
            Boolean active,
            User createdBy
    ) {
        this.createdBy = Objects.requireNonNull(createdBy, "Creating user is required");
        updateDetails(
                sku,
                name,
                category,
                description,
                costPrice,
                sellingPrice,
                imageUrl,
                material,
                dimensions,
                active == null || active,
                createdBy
        );
    }

    public void updateDetails(
            String sku,
            String name,
            ProductCategory category,
            String description,
            BigDecimal costPrice,
            BigDecimal sellingPrice,
            String imageUrl,
            String material,
            String dimensions,
            boolean active,
            User updatedBy
    ) {
        this.sku = Objects.requireNonNull(sku, "SKU is required");
        this.name = Objects.requireNonNull(name, "Product name is required");
        this.category = Objects.requireNonNull(category, "Category is required");
        this.description = Objects.requireNonNull(description, "Description is required");
        this.costPrice = Objects.requireNonNull(costPrice, "Cost price is required");
        this.sellingPrice = Objects.requireNonNull(sellingPrice, "Selling price is required");
        this.imageUrl = imageUrl;
        this.material = material;
        this.dimensions = dimensions;
        this.active = active;
        this.updatedBy = Objects.requireNonNull(updatedBy, "Updated by user is required");
    }

    public Long getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public ProductCategory getCategory() {
        return category;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getCostPrice() {
        return costPrice;
    }

    public BigDecimal getSellingPrice() {
        return sellingPrice;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public String getMaterial() {
        return material;
    }

    public String getDimensions() {
        return dimensions;
    }

    public boolean isActive() {
        return active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public User getUpdatedBy() {
        return updatedBy;
    }

    public Long getVersion() {
        return version;
    }
}
