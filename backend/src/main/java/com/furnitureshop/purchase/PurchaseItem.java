
package com.furnitureshop.purchase;

import com.furnitureshop.material.Material;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "purchase_items")
public class PurchaseItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(
                    name = "purchase_id",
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
    private Purchase purchase;

    @Column(name = "purchase_id", nullable = false)
    private Long purchaseId;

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

    @Column(
            name = "quantity_ordered",
            nullable = false,
            precision = 15,
            scale = 3
    )
    private BigDecimal quantityOrdered;

    @Column(
            name = "quantity_received",
            nullable = false,
            precision = 15,
            scale = 3
    )
    private BigDecimal quantityReceived = BigDecimal.ZERO;

    @Column(
            name = "unit_cost",
            nullable = false,
            precision = 14,
            scale = 2
    )
    private BigDecimal unitCost;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    protected PurchaseItem() {
    }

    public PurchaseItem(
            Purchase purchase,
            Material material,
            BigDecimal quantityOrdered,
            BigDecimal unitCost
    ) {
        Objects.requireNonNull(purchase, "Purchase is required");
        Objects.requireNonNull(material, "Material is required");
        Objects.requireNonNull(quantityOrdered, "Quantity is required");
        Objects.requireNonNull(unitCost, "Unit cost is required");

        if (purchase.getBranch() == null
                || purchase.getBranch().getId() == null
                || purchase.getId() == null) {
            throw new IllegalArgumentException(
                    "Purchase must be persisted and have a branch"
            );
        }

        if (material.getBranch() == null
                || material.getId() == null
                || material.getBranch().getId() == null) {
            throw new IllegalArgumentException(
                    "Material and material branch are required"
            );
        }

        Long branchId = purchase.getBranch().getId();

        if (!branchId.equals(material.getBranch().getId())) {
            throw new IllegalArgumentException(
                    "Purchase and material must belong to the same branch"
            );
        }

        if (quantityOrdered.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Ordered quantity must be greater than zero"
            );
        }

        validateDecimal(quantityOrdered, 15, 3, "Ordered quantity");

        if (unitCost.signum() < 0) {
            throw new IllegalArgumentException(
                    "Unit cost cannot be negative"
            );
        }

        validateDecimal(unitCost, 14, 2, "Unit cost");

        this.purchase = purchase;
        this.purchaseId = purchase.getId();
        this.branchId = branchId;
        this.material = material;
        this.materialId = material.getId();
        this.quantityOrdered = quantityOrdered;
        this.unitCost = unitCost;
    }

    private static void validateDecimal(
            BigDecimal value,
            int precision,
            int scale,
            String fieldName
    ) {
        if (value.scale() > scale || value.precision() - value.scale() > precision - scale) {
            throw new IllegalArgumentException(
                    fieldName + " exceeds the supported precision or scale"
            );
        }
    }

    public Long getId() {
        return id;
    }

    public Purchase getPurchase() {
        return purchase;
    }

    public Long getPurchaseId() {
        return purchaseId;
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

    public BigDecimal getQuantityOrdered() {
        return quantityOrdered;
    }

    public BigDecimal getQuantityReceived() {
        return quantityReceived;
    }

    public BigDecimal getUnitCost() {
        return unitCost;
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

    public void receive(BigDecimal quantity) {
        Objects.requireNonNull(quantity, "Received quantity is required");
        if (quantity.signum() <= 0 ||
                quantityReceived.add(quantity).compareTo(quantityOrdered) > 0) {
            throw new IllegalArgumentException(
                    "Received quantity must be positive and cannot exceed the remaining quantity"
            );
        }
        quantityReceived = quantityReceived.add(quantity);
    }

    public void updateDraftDetails(
            BigDecimal quantityOrdered,
            BigDecimal unitCost
    ) {
        Objects.requireNonNull(quantityOrdered, "Ordered quantity is required");
        Objects.requireNonNull(unitCost, "Unit cost is required");
        if (purchase.getStatus() != PurchaseStatus.DRAFT) {
            throw new IllegalStateException(
                    "Purchase items can only be changed while the purchase is a draft"
            );
        }
        if (quantityOrdered.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Ordered quantity must be greater than zero"
            );
        }
        validateDecimal(quantityOrdered, 15, 3, "Ordered quantity");
        if (unitCost.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Unit cost must be greater than zero"
            );
        }
        validateDecimal(unitCost, 14, 2, "Unit cost");
        if (quantityOrdered.compareTo(quantityReceived) < 0) {
            throw new IllegalArgumentException(
                    "Ordered quantity cannot be less than the quantity already received"
            );
        }
        this.quantityOrdered = quantityOrdered;
        this.unitCost = unitCost;
    }
}
