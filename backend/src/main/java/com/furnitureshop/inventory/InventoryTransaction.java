package com.furnitureshop.inventory;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.material.Material;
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
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Immutable
@Table(name = "inventory_transactions")
public class InventoryTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "branch_id",
            referencedColumnName = "id",
            nullable = false,
            insertable = false,
            updatable = false
    )
    private Branch branch;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(
                    name = "material_id",
                    referencedColumnName = "id",
                    nullable = false,
                    insertable = false,
                    updatable = false
            ),
            @JoinColumn(
                    name = "branch_id",
                    referencedColumnName = "branch_id",
                    nullable = false,
                    insertable = false,
                    updatable = false
            )
    })
    private Material material;

    @Column(name = "material_id", nullable = false)
    private Long materialId;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 30)
    private InventoryTransactionType transactionType;

    @Column(nullable = false, precision = 15, scale = 3)
    private BigDecimal quantity;

    @Column(name = "previous_stock", nullable = false, precision = 15, scale = 3)
    private BigDecimal previousStock;

    @Column(name = "new_stock", nullable = false, precision = 15, scale = 3)
    private BigDecimal newStock;

    @Enumerated(EnumType.STRING)
    @Column(name = "reference_type", length = 30)
    private InventoryReferenceType referenceType;

    @Column(name = "reference_id")
    private Long referenceId;

    @Column(length = 1000)
    private String reason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    protected InventoryTransaction() {
    }

    public InventoryTransaction(
            Branch branch,
            Material material,
            InventoryTransactionType transactionType,
            BigDecimal quantity,
            BigDecimal previousStock,
            BigDecimal newStock,
            InventoryReferenceType referenceType,
            Long referenceId,
            String reason,
            User createdBy
    ) {
        this.branch = Objects.requireNonNull(branch, "Branch is required");
        this.material = Objects.requireNonNull(material, "Material is required");
        this.transactionType = Objects.requireNonNull(
                transactionType,
                "Transaction type is required"
        );
        this.quantity = requirePositive(quantity, "Quantity");
        this.previousStock = requireNonNegative(previousStock, "Previous stock");
        this.newStock = requireNonNegative(newStock, "New stock");
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.createdBy = Objects.requireNonNull(createdBy, "Creating user is required");

        if (branch.getId() == null || material.getId() == null
                || material.getBranch() == null
                || material.getBranch().getId() == null
                || !branch.getId().equals(material.getBranch().getId())) {
            throw new IllegalArgumentException(
                    "Branch and material must be persisted and belong to the same branch"
            );
        }
        if (referenceId != null && referenceType == null) {
            throw new IllegalArgumentException(
                    "A reference type is required when a reference ID is provided"
            );
        }
        if (referenceId != null && referenceId <= 0) {
            throw new IllegalArgumentException("Reference ID must be greater than zero");
        }
        if (reason != null && reason.length() > 1000) {
            throw new IllegalArgumentException("Reason cannot exceed 1000 characters");
        }
        if (transactionType == InventoryTransactionType.ADJUSTMENT
                && (reason == null || reason.isBlank())) {
            throw new IllegalArgumentException(
                    "A nonblank reason is required for adjustment transactions"
            );
        }

        this.reason = reason == null ? null : reason.strip();
        this.branchId = branch.getId();
        this.materialId = material.getId();
    }

    private static BigDecimal requirePositive(BigDecimal value, String fieldName) {
        Objects.requireNonNull(value, fieldName + " is required");
        validateDecimal(value, fieldName);
        if (value.signum() <= 0) {
            throw new IllegalArgumentException(fieldName + " must be greater than zero");
        }
        return value;
    }

    private static BigDecimal requireNonNegative(BigDecimal value, String fieldName) {
        Objects.requireNonNull(value, fieldName + " is required");
        validateDecimal(value, fieldName);
        if (value.signum() < 0) {
            throw new IllegalArgumentException(fieldName + " cannot be negative");
        }
        return value;
    }

    private static void validateDecimal(BigDecimal value, String fieldName) {
        if (value.scale() > 3 || value.precision() - value.scale() > 12) {
            throw new IllegalArgumentException(
                    fieldName + " exceeds the supported precision or scale"
            );
        }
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

    public Material getMaterial() {
        return material;
    }

    public Long getMaterialId() {
        return materialId;
    }

    public InventoryTransactionType getTransactionType() {
        return transactionType;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getPreviousStock() {
        return previousStock;
    }

    public BigDecimal getNewStock() {
        return newStock;
    }

    public InventoryReferenceType getReferenceType() {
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
