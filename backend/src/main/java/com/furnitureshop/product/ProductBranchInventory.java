package com.furnitureshop.product;

import com.furnitureshop.branch.Branch;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "product_branch_inventory")
public class ProductBranchInventory {

    @EmbeddedId
    private ProductBranchInventoryId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("branchId")
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("productId")
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false)
    private long quantity;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    protected ProductBranchInventory() {
    }

    public ProductBranchInventory(Branch branch, Product product) {
        this.branch = Objects.requireNonNull(branch, "Branch is required");
        this.product = Objects.requireNonNull(product, "Product is required");
        if (branch.getId() == null || product.getId() == null) {
            throw new IllegalArgumentException(
                    "Branch and product must be persisted before assignment"
            );
        }
        this.id = new ProductBranchInventoryId(branch.getId(), product.getId());
        this.quantity = 0;
    }

    public ProductBranchInventoryId getId() {
        return id;
    }

    public Branch getBranch() {
        return branch;
    }

    public Product getProduct() {
        return product;
    }

    public long getQuantity() {
        return quantity;
    }

    public void updateQuantity(long quantity) {
        if (quantity < 0) {
            throw new IllegalArgumentException("Product stock cannot be negative");
        }
        this.quantity = quantity;
    }

    public Long getVersion() {
        return version;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
