package com.furnitureshop.inventory;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.product.Product;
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
import org.hibernate.annotations.Immutable;

import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Immutable
@Table(name = "product_inventory_transactions")
public class ProductInventoryTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id", insertable = false, updatable = false)
    private Branch branch;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", insertable = false, updatable = false)
    private Product product;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 20)
    private ProductInventoryTransactionType transactionType;

    @Column(nullable = false)
    private long quantity;

    @Column(name = "previous_stock", nullable = false)
    private long previousStock;

    @Column(name = "new_stock", nullable = false)
    private long newStock;

    @Enumerated(EnumType.STRING)
    @Column(name = "reference_type", length = 30)
    private ProductInventoryReferenceType referenceType;

    @Column(name = "reference_id")
    private Long referenceId;

    @Column(length = 1000)
    private String reason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    protected ProductInventoryTransaction() {
    }

    public ProductInventoryTransaction(
            Branch branch,
            Product product,
            ProductInventoryTransactionType transactionType,
            long quantity,
            long previousStock,
            long newStock,
            ProductInventoryReferenceType referenceType,
            Long referenceId,
            String reason,
            User createdBy
    ) {
        this.branch = Objects.requireNonNull(branch, "Branch is required");
        this.product = Objects.requireNonNull(product, "Product is required");
        this.transactionType = Objects.requireNonNull(
                transactionType,
                "Transaction type is required"
        );
        if (branch.getId() == null || product.getId() == null) {
            throw new IllegalArgumentException(
                    "Branch and product must be persisted before recording stock"
            );
        }
        if (quantity <= 0 || previousStock < 0 || newStock < 0) {
            throw new IllegalArgumentException("Product stock values are invalid");
        }
        boolean snapshotsMatchType = switch (transactionType) {
            case STOCK_IN -> newStock > previousStock
                    && newStock - previousStock == quantity;
            case STOCK_OUT -> previousStock > newStock
                    && previousStock - newStock == quantity;
            case ADJUSTMENT -> previousStock != newStock
                    && Math.abs(newStock - previousStock) == quantity;
        };
        if (!snapshotsMatchType) {
            throw new IllegalArgumentException(
                    "Product stock snapshots do not match the movement"
            );
        }
        if (referenceId != null && (referenceId <= 0 || referenceType == null)) {
            throw new IllegalArgumentException("A valid reference type and ID are required");
        }
        if ((transactionType == ProductInventoryTransactionType.STOCK_IN
                || transactionType == ProductInventoryTransactionType.STOCK_OUT)
                && (referenceType == null || referenceId == null)) {
            throw new IllegalArgumentException(
                    "Stock-in and stock-out movements require a business reference"
            );
        }
        if (transactionType == ProductInventoryTransactionType.ADJUSTMENT
                && (reason == null || reason.isBlank())) {
            throw new IllegalArgumentException(
                    "A nonblank reason is required for product stock adjustments"
            );
        }
        if (reason != null && reason.strip().length() > 1000) {
            throw new IllegalArgumentException("Reason cannot exceed 1000 characters");
        }

        this.branchId = branch.getId();
        this.productId = product.getId();
        this.quantity = quantity;
        this.previousStock = previousStock;
        this.newStock = newStock;
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.reason = reason == null ? null : reason.strip();
        this.createdBy = Objects.requireNonNull(createdBy, "Creating user is required");
    }

    public Long getId() {
        return id;
    }

    public Branch getBranch() {
        return branch;
    }

    public Long getBranchId() {
        return branchId;
    }

    public Product getProduct() {
        return product;
    }

    public Long getProductId() {
        return productId;
    }

    public ProductInventoryTransactionType getTransactionType() {
        return transactionType;
    }

    public long getQuantity() {
        return quantity;
    }

    public long getPreviousStock() {
        return previousStock;
    }

    public long getNewStock() {
        return newStock;
    }

    public ProductInventoryReferenceType getReferenceType() {
        return referenceType;
    }

    public Long getReferenceId() {
        return referenceId;
    }

    public String getReason() {
        return reason;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
