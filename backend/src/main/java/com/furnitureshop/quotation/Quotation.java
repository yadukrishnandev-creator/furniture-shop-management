
package com.furnitureshop.quotation;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.customer.Customer;
import com.furnitureshop.sales.SalesOrder;
import com.furnitureshop.user.User;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "quotations")
public class Quotation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id", insertable = false, updatable = false)
    private Branch branch;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(name = "customer_id", referencedColumnName = "id",
                    insertable = false, updatable = false),
            @JoinColumn(name = "branch_id", referencedColumnName = "branch_id",
                    insertable = false, updatable = false)
    })
    private Customer customer;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "quotation_number", nullable = false, length = 50)
    private String quotationNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private QuotationStatus status = QuotationStatus.DRAFT;

    @Column(name = "valid_until")
    private LocalDate validUntil;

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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "converted_sales_order_id")
    private SalesOrder convertedSalesOrder;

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

    protected Quotation() {
    }

    public Quotation(
            Branch branch,
            Customer customer,
            String quotationNumber,
            LocalDate validUntil,
            User createdBy,
            String notes
    ) {
        Objects.requireNonNull(branch, "Branch is required");
        Objects.requireNonNull(customer, "Customer is required");

        if (branch.getId() == null || customer.getBranch() == null
                || !branch.getId().equals(customer.getBranch().getId())) {
            throw new IllegalArgumentException(
                    "Quotation customer must belong to the quotation branch"
            );
        }

        this.branchId = branch.getId();
        this.customerId = Objects.requireNonNull(customer.getId());
        this.customer = customer;
        this.quotationNumber = Objects.requireNonNull(quotationNumber);
        this.validUntil = validUntil;
        this.createdBy = Objects.requireNonNull(createdBy);
        this.updatedBy = createdBy;
        this.notes = notes;
    }

    public void updateDraft(
            String notes,
            LocalDate validUntil,
            BigDecimal subtotal,
            BigDecimal discountTotal,
            BigDecimal taxTotal,
            BigDecimal grandTotal,
            User updatedBy
    ) {
        if (status != QuotationStatus.DRAFT) {
            throw new IllegalStateException("Only draft quotations can be edited");
        }

        this.notes = notes;
        this.validUntil = validUntil;
        this.subtotal = Objects.requireNonNull(subtotal);
        this.discountTotal = Objects.requireNonNull(discountTotal);
        this.taxTotal = Objects.requireNonNull(taxTotal);
        this.grandTotal = Objects.requireNonNull(grandTotal);
        this.updatedBy = Objects.requireNonNull(updatedBy);
    }

    public void changeStatus(QuotationStatus newStatus, User updatedBy) {
        Objects.requireNonNull(newStatus);

        if (status != QuotationStatus.DRAFT
                && status != QuotationStatus.SENT) {
            throw new IllegalStateException(
                    "Quotation cannot change status from " + status
            );
        }

        boolean validTransition =
                (status == QuotationStatus.DRAFT
                        && newStatus == QuotationStatus.SENT)
                        || (status == QuotationStatus.SENT
                        && (newStatus == QuotationStatus.ACCEPTED
                        || newStatus == QuotationStatus.REJECTED
                        || newStatus == QuotationStatus.EXPIRED
                        || newStatus == QuotationStatus.CANCELLED));

        if (!validTransition) {
            throw new IllegalStateException("Invalid quotation status transition");
        }

        this.status = newStatus;
        this.updatedBy = Objects.requireNonNull(updatedBy);
    }

    public void markConverted(SalesOrder salesOrder, User updatedBy) {
        if (status != QuotationStatus.ACCEPTED) {
            throw new IllegalStateException(
                    "Only accepted quotations can be converted"
            );
        }

        this.convertedSalesOrder = Objects.requireNonNull(salesOrder);
        this.status = QuotationStatus.CONVERTED;
        this.updatedBy = Objects.requireNonNull(updatedBy);
    }

    public Long getId() { return id; }
    public Long getBranchId() { return branchId; }
    public Long getCustomerId() { return customerId; }
    public Customer getCustomer() { return customer; }
    public String getQuotationNumber() { return quotationNumber; }
    public QuotationStatus getStatus() { return status; }
    public LocalDate getValidUntil() { return validUntil; }
    public String getCurrency() { return currency; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getDiscountTotal() { return discountTotal; }
    public BigDecimal getTaxTotal() { return taxTotal; }
    public BigDecimal getGrandTotal() { return grandTotal; }
    public String getNotes() { return notes; }
    public SalesOrder getConvertedSalesOrder() { return convertedSalesOrder; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public User getCreatedBy() { return createdBy; }
    public User getUpdatedBy() { return updatedBy; }
    public Long getVersion() { return version; }
}
