
package com.furnitureshop.purchase;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.supplier.Supplier;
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
import jakarta.persistence.Version;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "purchases")
public class Purchase {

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

    @Column(name = "branch_id", insertable = false, updatable = false)
    private Long branchId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(
                    name = "supplier_id",
                    referencedColumnName = "id",
                    nullable = false
            ),
            @JoinColumn(
                    name = "branch_id",
                    referencedColumnName = "branch_id",
                    nullable = false
            )
    })
    private Supplier supplier;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PurchaseStatus status = PurchaseStatus.DRAFT;

    @Column(name = "expected_delivery_date")
    private LocalDate expectedDeliveryDate;

    @Column(length = 1000)
    private String notes;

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

    protected Purchase() {
    }

    public Purchase(
            Branch branch,
            Supplier supplier,
            LocalDate expectedDeliveryDate,
            String notes,
            User createdBy
    ) {
        Objects.requireNonNull(branch, "Branch is required");
        Objects.requireNonNull(supplier, "Supplier is required");
        Objects.requireNonNull(createdBy, "Created by user is required");

        Branch supplierBranch = Objects.requireNonNull(
                supplier.getBranch(),
                "Supplier branch is required"
        );

        if (!supplier.isActive()) {
            throw new IllegalArgumentException(
                    "Inactive suppliers cannot be used for purchases"
            );
        }

        if (branch.getId() == null
                || supplierBranch.getId() == null
                || !branch.getId().equals(supplierBranch.getId())) {
            throw new IllegalArgumentException(
                    "Purchase branch must match supplier branch"
            );
        }

        if (notes != null && notes.length() > 1000) {
            throw new IllegalArgumentException(
                    "Notes cannot exceed 1000 characters"
            );
        }

        this.branch = branch;
        this.supplier = supplier;
        this.expectedDeliveryDate = expectedDeliveryDate;
        this.notes = notes;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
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

    public Supplier getSupplier() {
        return supplier;
    }

    public PurchaseStatus getStatus() {
        return status;
    }

    public LocalDate getExpectedDeliveryDate() {
        return expectedDeliveryDate;
    }

    public String getNotes() {
        return notes;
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

    public void updateDraftDetails(
            Supplier supplier,
            LocalDate expectedDeliveryDate,
            String notes,
            User updatedBy
    ) {
        requireDraft();
        Objects.requireNonNull(supplier, "Supplier is required");
        if (!supplier.isActive()
                || supplier.getBranch() == null
                || supplier.getBranch().getId() == null
                || branch.getId() == null
                || !branch.getId().equals(supplier.getBranch().getId())) {
            throw new IllegalArgumentException(
                    "An active supplier from the purchase branch is required"
            );
        }
        this.supplier = supplier;
        this.expectedDeliveryDate = expectedDeliveryDate;
        this.notes = notes;
        this.updatedBy = Objects.requireNonNull(updatedBy, "Updated by user is required");
    }

    public void recordDraftItemChange(User updatedBy) {
        requireDraft();
        this.updatedBy = Objects.requireNonNull(
                updatedBy,
                "Updated by user is required"
        );
    }

    public void placeOrder(User updatedBy) {
        requireDraft();
        this.status = PurchaseStatus.ORDERED;
        this.updatedBy = Objects.requireNonNull(updatedBy, "Updated by user is required");
    }

    public void recordReceipt(boolean fullyReceived, User updatedBy) {
        if (status != PurchaseStatus.ORDERED &&
                status != PurchaseStatus.PARTIALLY_RECEIVED) {
            throw new IllegalStateException("Only ordered purchases can receive goods");
        }
        this.status = fullyReceived
                ? PurchaseStatus.RECEIVED
                : PurchaseStatus.PARTIALLY_RECEIVED;
        this.updatedBy = Objects.requireNonNull(updatedBy, "Updated by user is required");
    }

    public void cancel(User updatedBy) {
        if (status == PurchaseStatus.RECEIVED ||
                status == PurchaseStatus.CANCELLED) {
            throw new IllegalStateException("Purchase cannot be cancelled in its current status");
        }
        this.status = PurchaseStatus.CANCELLED;
        this.updatedBy = Objects.requireNonNull(updatedBy, "Updated by user is required");
    }

    private void requireDraft() {
        if (status != PurchaseStatus.DRAFT) {
            throw new IllegalStateException("Only draft purchases can be modified");
        }
    }
}
