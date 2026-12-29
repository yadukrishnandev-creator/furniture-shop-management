package com.furnitureshop.sales;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.customer.Customer;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "sales_orders")
public class SalesOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id", nullable = false, insertable = false, updatable = false)
    private Branch branch;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(
                    name = "customer_id",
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
    private Customer customer;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SalesOrderStatus status = SalesOrderStatus.DRAFT;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(name = "discount_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal discountTotal = BigDecimal.ZERO;

    @Column(name = "tax_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal taxTotal = BigDecimal.ZERO;

    @Column(name = "grand_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal grandTotal = BigDecimal.ZERO;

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

    protected SalesOrder() {
    }

    public SalesOrder(Branch branch, Customer customer, User createdBy, String notes) {
        Objects.requireNonNull(branch, "Branch is required");
        Objects.requireNonNull(customer, "Customer is required");
        if (branch.getId() == null || customer.getBranch() == null
                || !branch.getId().equals(customer.getBranch().getId())) {
            throw new IllegalArgumentException(
                    "Sales order customer must belong to the order branch"
            );
        }
        this.branchId = branch.getId();
        this.customerId = Objects.requireNonNull(customer.getId(), "Customer must be persisted");
        this.customer = customer;
        this.createdBy = Objects.requireNonNull(createdBy, "Creating user is required");
        this.updatedBy = createdBy;
        this.notes = notes;
    }

    public void updateDraft(
            String notes,
            BigDecimal subtotal,
            BigDecimal discountTotal,
            BigDecimal taxTotal,
            BigDecimal grandTotal,
            User updatedBy
    ) {
        if (status != SalesOrderStatus.DRAFT) {
            throw new IllegalStateException("Only draft sales orders can be edited");
        }
        this.notes = notes;
        this.subtotal = Objects.requireNonNull(subtotal, "Subtotal is required");
        this.discountTotal = Objects.requireNonNull(discountTotal, "Discount total is required");
        this.taxTotal = Objects.requireNonNull(taxTotal, "Tax total is required");
        this.grandTotal = Objects.requireNonNull(grandTotal, "Grand total is required");
        this.updatedBy = Objects.requireNonNull(updatedBy, "Updating user is required");
    }

    public void confirm(
            BigDecimal subtotal,
            BigDecimal discountTotal,
            BigDecimal taxTotal,
            BigDecimal grandTotal,
            User confirmedBy
    ) {
        if (status != SalesOrderStatus.DRAFT) {
            throw new IllegalStateException("Only draft sales orders can be confirmed");
        }
        this.subtotal = Objects.requireNonNull(subtotal, "Subtotal is required");
        this.discountTotal = Objects.requireNonNull(discountTotal, "Discount total is required");
        this.taxTotal = Objects.requireNonNull(taxTotal, "Tax total is required");
        this.grandTotal = Objects.requireNonNull(grandTotal, "Grand total is required");
        this.status = SalesOrderStatus.CONFIRMED;
        this.updatedBy = Objects.requireNonNull(confirmedBy, "Confirming user is required");
    }

    public void recordFulfilment(boolean fullyFulfilled, User updatedBy) {
        if (status != SalesOrderStatus.CONFIRMED
                && status != SalesOrderStatus.PARTIALLY_FULFILLED) {
            throw new IllegalStateException(
                    "Only confirmed orders can have fulfilment recorded"
            );
        }
        this.status = fullyFulfilled
                ? SalesOrderStatus.FULFILLED
                : SalesOrderStatus.PARTIALLY_FULFILLED;
        this.updatedBy = Objects.requireNonNull(updatedBy, "Updating user is required");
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

    public Customer getCustomer() {
        return customer;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public SalesOrderStatus getStatus() {
        return status;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getDiscountTotal() {
        return discountTotal;
    }

    public BigDecimal getTaxTotal() {
        return taxTotal;
    }

    public BigDecimal getGrandTotal() {
        return grandTotal;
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
}
