
package com.furnitureshop.sales;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.user.User;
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
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Immutable
@Table(name = "sales_invoices")
public class SalesInvoice {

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
    @JoinColumn(
            name = "branch_id",
            nullable = false,
            insertable = false,
            updatable = false
    )
    private Branch branch;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "invoice_number", nullable = false, length = 64)
    private String invoiceNumber;

    @Column(name = "fiscal_period", nullable = false, length = 9)
    private String fiscalPeriod;

    @Column(name = "sequence_number", nullable = false)
    private long sequenceNumber;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "branch_code_snapshot", nullable = false, length = 20)
    private String branchCodeSnapshot;

    @Column(name = "branch_name_snapshot", nullable = false, length = 120)
    private String branchNameSnapshot;

    @Column(name = "branch_address_snapshot", nullable = false, length = 500)
    private String branchAddressSnapshot;

    @Column(name = "customer_name_snapshot", nullable = false, length = 120)
    private String customerNameSnapshot;

    @Column(name = "customer_phone_snapshot", nullable = false, length = 15)
    private String customerPhoneSnapshot;

    @Column(name = "customer_email_snapshot", length = 150)
    private String customerEmailSnapshot;

    @Column(name = "customer_address_snapshot", nullable = false, length = 500)
    private String customerAddressSnapshot;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "discount_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal discountTotal;

    @Column(name = "tax_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal taxTotal;

    @Column(name = "grand_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal grandTotal;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "issued_by", nullable = false)
    private User issuedBy;

    @Column(name = "issued_at", insertable = false, updatable = false)
    private LocalDateTime issuedAt;

    protected SalesInvoice() {
    }

    public SalesInvoice(
            SalesOrder salesOrder,
            String invoiceNumber,
            String fiscalPeriod,
            long sequenceNumber,
            String branchCodeSnapshot,
            String branchNameSnapshot,
            String branchAddressSnapshot,
            String customerNameSnapshot,
            String customerPhoneSnapshot,
            String customerEmailSnapshot,
            String customerAddressSnapshot,
            BigDecimal subtotal,
            BigDecimal discountTotal,
            BigDecimal taxTotal,
            BigDecimal grandTotal,
            User issuedBy
    ) {
        this.salesOrder = Objects.requireNonNull(
                salesOrder,
                "Sales order is required"
        );
        this.salesOrderId = Objects.requireNonNull(
                salesOrder.getId(),
                "Order must be persisted"
        );
        this.branchId = Objects.requireNonNull(
                salesOrder.getBranchId(),
                "Order branch is required"
        );

        this.invoiceNumber = Objects.requireNonNull(
                invoiceNumber,
                "Invoice number is required"
        );
        this.fiscalPeriod = Objects.requireNonNull(
                fiscalPeriod,
                "Fiscal period is required"
        );
        this.sequenceNumber = sequenceNumber;

        this.branchCodeSnapshot = Objects.requireNonNull(
                branchCodeSnapshot,
                "Branch code snapshot is required"
        );
        this.branchNameSnapshot = Objects.requireNonNull(
                branchNameSnapshot,
                "Branch name snapshot is required"
        );
        this.branchAddressSnapshot = Objects.requireNonNull(
                branchAddressSnapshot,
                "Branch address snapshot is required"
        );

        this.customerNameSnapshot = Objects.requireNonNull(
                customerNameSnapshot,
                "Customer name snapshot is required"
        );
        this.customerPhoneSnapshot = Objects.requireNonNull(
                customerPhoneSnapshot,
                "Customer phone snapshot is required"
        );
        this.customerEmailSnapshot = customerEmailSnapshot;
        this.customerAddressSnapshot = Objects.requireNonNull(
                customerAddressSnapshot,
                "Customer address snapshot is required"
        );

        this.subtotal = Objects.requireNonNull(
                subtotal,
                "Subtotal is required"
        );
        this.discountTotal = Objects.requireNonNull(
                discountTotal,
                "Discount total is required"
        );
        this.taxTotal = Objects.requireNonNull(
                taxTotal,
                "Tax total is required"
        );
        this.grandTotal = Objects.requireNonNull(
                grandTotal,
                "Grand total is required"
        );

        this.issuedBy = Objects.requireNonNull(
                issuedBy,
                "Issuing user is required"
        );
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

    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public String getFiscalPeriod() {
        return fiscalPeriod;
    }

    public long getSequenceNumber() {
        return sequenceNumber;
    }

    public String getCurrency() {
        return currency;
    }

    public String getBranchCodeSnapshot() {
        return branchCodeSnapshot;
    }

    public String getBranchNameSnapshot() {
        return branchNameSnapshot;
    }

    public String getBranchAddressSnapshot() {
        return branchAddressSnapshot;
    }

    public String getCustomerNameSnapshot() {
        return customerNameSnapshot;
    }

    public String getCustomerPhoneSnapshot() {
        return customerPhoneSnapshot;
    }

    public String getCustomerEmailSnapshot() {
        return customerEmailSnapshot;
    }

    public String getCustomerAddressSnapshot() {
        return customerAddressSnapshot;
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

    public User getIssuedBy() {
        return issuedBy;
    }

    public LocalDateTime getIssuedAt() {
        return issuedAt;
    }
}
