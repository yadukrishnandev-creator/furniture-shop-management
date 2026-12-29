package com.furnitureshop.sales;

import com.furnitureshop.branch.Branch;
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

import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Immutable
@Table(name = "sales_fulfilments")
public class SalesFulfilment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(
                    name = "sales_order_id",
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
    private SalesOrder salesOrder;

    @Column(name = "sales_order_id", nullable = false)
    private Long salesOrderId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id", nullable = false, insertable = false, updatable = false)
    private Branch branch;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SalesFulfilmentStatus status = SalesFulfilmentStatus.COMPLETED;

    @Column(name = "idempotency_key", nullable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String requestHash;

    @Column(length = 1000)
    private String notes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fulfilled_by", nullable = false)
    private User fulfilledBy;

    @Column(name = "fulfilled_at", insertable = false, updatable = false)
    private LocalDateTime fulfilledAt;

    protected SalesFulfilment() {
    }

    public SalesFulfilment(
            SalesOrder salesOrder,
            String idempotencyKey,
            String requestHash,
            String notes,
            User fulfilledBy
    ) {
        this.salesOrder = Objects.requireNonNull(salesOrder, "Sales order is required");
        this.salesOrderId = Objects.requireNonNull(salesOrder.getId(), "Order must be persisted");
        this.branchId = Objects.requireNonNull(salesOrder.getBranchId(), "Order branch is required");
        this.idempotencyKey = Objects.requireNonNull(
                idempotencyKey,
                "Idempotency key is required"
        );
        this.requestHash = Objects.requireNonNull(requestHash, "Request hash is required");
        this.notes = notes;
        this.fulfilledBy = Objects.requireNonNull(fulfilledBy, "Fulfilling user is required");
    }

    public Long getId() {
        return id;
    }

    public SalesOrder getSalesOrder() {
        return salesOrder;
    }

    public Long getSalesOrderId() {
        return salesOrderId;
    }

    public Branch getBranch() {
        return branch;
    }

    public Long getBranchId() {
        return branchId;
    }

    public SalesFulfilmentStatus getStatus() {
        return status;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public String getNotes() {
        return notes;
    }

    public User getFulfilledBy() {
        return fulfilledBy;
    }

    public LocalDateTime getFulfilledAt() {
        return fulfilledAt;
    }
}
