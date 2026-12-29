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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Immutable
@Table(name = "sales_payments")
public class SalesPayment {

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

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 30)
    private SalesPaymentMethod paymentMethod;

    @Column(name = "payment_date", insertable = false, updatable = false)
    private LocalDateTime paymentDate;

    @Column(name = "reference_number", length = 100)
    private String referenceNumber;

    @Column(name = "idempotency_key", nullable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String requestHash;

    @Column(length = 1000)
    private String notes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    protected SalesPayment() {
    }

    public SalesPayment(
            SalesOrder salesOrder,
            BigDecimal amount,
            SalesPaymentMethod paymentMethod,
            String referenceNumber,
            String idempotencyKey,
            String requestHash,
            String notes,
            User createdBy
    ) {
        this.salesOrder = Objects.requireNonNull(salesOrder, "Sales order is required");
        this.salesOrderId = Objects.requireNonNull(salesOrder.getId(), "Order must be persisted");
        this.branchId = Objects.requireNonNull(salesOrder.getBranchId(), "Order branch is required");
        this.amount = Objects.requireNonNull(amount, "Payment amount is required");
        this.paymentMethod = Objects.requireNonNull(paymentMethod, "Payment method is required");
        this.referenceNumber = referenceNumber;
        this.idempotencyKey = Objects.requireNonNull(
                idempotencyKey,
                "Idempotency key is required"
        );
        this.requestHash = Objects.requireNonNull(requestHash, "Request hash is required");
        this.notes = notes;
        this.createdBy = Objects.requireNonNull(createdBy, "Creating user is required");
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

    public BigDecimal getAmount() {
        return amount;
    }

    public SalesPaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public LocalDateTime getPaymentDate() {
        return paymentDate;
    }

    public String getReferenceNumber() {
        return referenceNumber;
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

    public User getCreatedBy() {
        return createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
