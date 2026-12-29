package com.furnitureshop.sales;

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
import java.util.Objects;

@Entity
@Immutable
@Table(name = "sales_invoice_items")
public class SalesInvoiceItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(
                    name = "invoice_id",
                    referencedColumnName = "id",
                    nullable = false,
                    insertable = false,
                    updatable = false
            ),
            @JoinColumn(
                    name = "sales_order_id",
                    referencedColumnName = "sales_order_id",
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
    private SalesInvoice invoice;

    @Column(name = "invoice_id", nullable = false)
    private Long invoiceId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(
                    name = "sales_order_item_id",
                    referencedColumnName = "id",
                    nullable = false,
                    insertable = false,
                    updatable = false
            ),
            @JoinColumn(
                    name = "sales_order_id",
                    referencedColumnName = "sales_order_id",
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
    private SalesOrderItem salesOrderItem;

    @Column(name = "sales_order_id", nullable = false)
    private Long salesOrderId;

    @Column(name = "sales_order_item_id", nullable = false)
    private Long salesOrderItemId;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "product_sku_snapshot", nullable = false, length = 64)
    private String productSkuSnapshot;

    @Column(name = "product_name_snapshot", nullable = false, length = 120)
    private String productNameSnapshot;

    @Column(name = "product_category_snapshot", nullable = false, length = 30)
    private String productCategorySnapshot;

    @Column(name = "product_description_snapshot", nullable = false, length = 1000)
    private String productDescriptionSnapshot;

    @Column(name = "product_material_snapshot", length = 255)
    private String productMaterialSnapshot;

    @Column(name = "product_dimensions_snapshot", length = 255)
    private String productDimensionsSnapshot;

    @Column(name = "product_image_url_snapshot", length = 2048)
    private String productImageUrlSnapshot;

    @Column(nullable = false)
    private long quantity;

    @Column(name = "unit_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal unitPrice;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false, length = 20)
    private SalesDiscountType discountType;

    @Column(name = "discount_value", nullable = false, precision = 14, scale = 2)
    private BigDecimal discountValue;

    @Column(name = "gross_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal grossAmount;

    @Column(name = "discount_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal discountAmount;

    @Column(name = "gst_code_snapshot", length = 30)
    private String gstCodeSnapshot;

    @Column(name = "gst_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal gstRate;

    @Column(name = "taxable_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal taxableAmount;

    @Column(name = "tax_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal taxAmount;

    @Column(name = "line_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal lineTotal;

    protected SalesInvoiceItem() {
    }

    public SalesInvoiceItem(
            SalesInvoice invoice,
            SalesOrderItem salesOrderItem,
            String productSkuSnapshot,
            String productNameSnapshot,
            String productCategorySnapshot,
            String productDescriptionSnapshot,
            String productMaterialSnapshot,
            String productDimensionsSnapshot,
            String productImageUrlSnapshot,
            long quantity,
            BigDecimal unitPrice,
            SalesDiscountType discountType,
            BigDecimal discountValue,
            BigDecimal grossAmount,
            BigDecimal discountAmount,
            String gstCodeSnapshot,
            BigDecimal gstRate,
            BigDecimal taxableAmount,
            BigDecimal taxAmount,
            BigDecimal lineTotal
    ) {
        this.invoice = Objects.requireNonNull(invoice, "Invoice is required");
        this.invoiceId = Objects.requireNonNull(invoice.getId(), "Invoice must be persisted");
        this.salesOrderItem = Objects.requireNonNull(
                salesOrderItem,
                "Sales order item is required"
        );
        this.salesOrderItemId = Objects.requireNonNull(
                salesOrderItem.getId(),
                "Sales order item must be persisted"
        );
        if (!Objects.equals(invoice.getSalesOrderId(), salesOrderItem.getSalesOrderId())
                || !Objects.equals(invoice.getBranchId(), salesOrderItem.getBranchId())) {
            throw new IllegalArgumentException(
                    "Invoice and order item must belong to the same order and branch"
            );
        }
        this.salesOrderId = invoice.getSalesOrderId();
        this.branchId = invoice.getBranchId();
        this.productSkuSnapshot = Objects.requireNonNull(
                productSkuSnapshot,
                "Product SKU snapshot is required"
        );
        this.productNameSnapshot = Objects.requireNonNull(
                productNameSnapshot,
                "Product name snapshot is required"
        );
        this.productCategorySnapshot = Objects.requireNonNull(
                productCategorySnapshot,
                "Product category snapshot is required"
        );
        this.productDescriptionSnapshot = Objects.requireNonNull(
                productDescriptionSnapshot,
                "Product description snapshot is required"
        );
        this.productMaterialSnapshot = productMaterialSnapshot;
        this.productDimensionsSnapshot = productDimensionsSnapshot;
        this.productImageUrlSnapshot = productImageUrlSnapshot;
        this.quantity = quantity;
        this.unitPrice = Objects.requireNonNull(unitPrice, "Unit price is required");
        this.discountType = Objects.requireNonNull(discountType, "Discount type is required");
        this.discountValue = Objects.requireNonNull(discountValue, "Discount value is required");
        this.grossAmount = Objects.requireNonNull(grossAmount, "Gross amount is required");
        this.discountAmount = Objects.requireNonNull(discountAmount, "Discount amount is required");
        this.gstCodeSnapshot = gstCodeSnapshot;
        this.gstRate = Objects.requireNonNull(gstRate, "GST rate is required");
        this.taxableAmount = Objects.requireNonNull(taxableAmount, "Taxable amount is required");
        this.taxAmount = Objects.requireNonNull(taxAmount, "Tax amount is required");
        this.lineTotal = Objects.requireNonNull(lineTotal, "Line total is required");
    }

    public Long getId() {
        return id;
    }

    public SalesInvoice getInvoice() {
        return invoice;
    }

    public Long getInvoiceId() {
        return invoiceId;
    }

    public SalesOrderItem getSalesOrderItem() {
        return salesOrderItem;
    }

    public Long getSalesOrderId() {
        return salesOrderId;
    }

    public Long getSalesOrderItemId() {
        return salesOrderItemId;
    }

    public Long getBranchId() {
        return branchId;
    }

    public String getProductSkuSnapshot() {
        return productSkuSnapshot;
    }

    public String getProductNameSnapshot() {
        return productNameSnapshot;
    }

    public String getProductCategorySnapshot() {
        return productCategorySnapshot;
    }

    public String getProductDescriptionSnapshot() {
        return productDescriptionSnapshot;
    }

    public String getProductMaterialSnapshot() {
        return productMaterialSnapshot;
    }

    public String getProductDimensionsSnapshot() {
        return productDimensionsSnapshot;
    }

    public String getProductImageUrlSnapshot() {
        return productImageUrlSnapshot;
    }

    public long getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public SalesDiscountType getDiscountType() {
        return discountType;
    }

    public BigDecimal getDiscountValue() {
        return discountValue;
    }

    public BigDecimal getGrossAmount() {
        return grossAmount;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public String getGstCodeSnapshot() {
        return gstCodeSnapshot;
    }

    public BigDecimal getGstRate() {
        return gstRate;
    }

    public BigDecimal getTaxableAmount() {
        return taxableAmount;
    }

    public BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }
}
