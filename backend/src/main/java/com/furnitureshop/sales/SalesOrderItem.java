package com.furnitureshop.sales;

import com.furnitureshop.product.Product;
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
@Table(name = "sales_order_items")
public class SalesOrderItem {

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

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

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

    @Column(name = "quantity_ordered", nullable = false)
    private long quantityOrdered;

    @Column(name = "quantity_fulfilled", nullable = false)
    private long quantityFulfilled;

    @Column(name = "unit_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "price_overridden", nullable = false)
    private boolean priceOverridden;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false, length = 20)
    private SalesDiscountType discountType;

    @Column(name = "discount_value", nullable = false, precision = 14, scale = 2)
    private BigDecimal discountValue;

    @Column(name = "gross_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal grossAmount;

    @Column(name = "discount_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal discountAmount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "gst_configuration_id")
    private GstConfiguration gstConfiguration;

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

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    protected SalesOrderItem() {
    }

    public SalesOrderItem(
            SalesOrder salesOrder,
            Product product,
            String productSkuSnapshot,
            String productNameSnapshot,
            String productCategorySnapshot,
            String productDescriptionSnapshot,
            String productMaterialSnapshot,
            String productDimensionsSnapshot,
            String productImageUrlSnapshot,
            long quantityOrdered,
            long quantityFulfilled,
            BigDecimal unitPrice,
            boolean priceOverridden,
            SalesDiscountType discountType,
            BigDecimal discountValue,
            BigDecimal grossAmount,
            BigDecimal discountAmount,
            GstConfiguration gstConfiguration,
            String gstCodeSnapshot,
            BigDecimal gstRate,
            BigDecimal taxableAmount,
            BigDecimal taxAmount,
            BigDecimal lineTotal
    ) {
        this.salesOrder = Objects.requireNonNull(salesOrder, "Sales order is required");
        this.salesOrderId = Objects.requireNonNull(salesOrder.getId(), "Order must be persisted");
        this.branchId = Objects.requireNonNull(salesOrder.getBranchId(), "Order branch is required");
        this.product = Objects.requireNonNull(product, "Product is required");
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
        this.quantityOrdered = quantityOrdered;
        this.quantityFulfilled = quantityFulfilled;
        this.unitPrice = Objects.requireNonNull(unitPrice, "Unit price is required");
        this.priceOverridden = priceOverridden;
        this.discountType = Objects.requireNonNull(discountType, "Discount type is required");
        this.discountValue = Objects.requireNonNull(discountValue, "Discount value is required");
        this.grossAmount = Objects.requireNonNull(grossAmount, "Gross amount is required");
        this.discountAmount = Objects.requireNonNull(discountAmount, "Discount amount is required");
        this.gstConfiguration = gstConfiguration;
        this.gstCodeSnapshot = gstCodeSnapshot;
        this.gstRate = Objects.requireNonNull(gstRate, "GST rate is required");
        this.taxableAmount = Objects.requireNonNull(taxableAmount, "Taxable amount is required");
        this.taxAmount = Objects.requireNonNull(taxAmount, "Tax amount is required");
        this.lineTotal = Objects.requireNonNull(lineTotal, "Line total is required");
    }

    public void updateDraftDetails(
            Product product,
            String productSkuSnapshot,
            String productNameSnapshot,
            String productCategorySnapshot,
            String productDescriptionSnapshot,
            String productMaterialSnapshot,
            String productDimensionsSnapshot,
            String productImageUrlSnapshot,
            long quantityOrdered,
            BigDecimal unitPrice,
            boolean priceOverridden,
            SalesDiscountType discountType,
            BigDecimal discountValue,
            BigDecimal grossAmount,
            BigDecimal discountAmount,
            GstConfiguration gstConfiguration,
            String gstCodeSnapshot,
            BigDecimal gstRate,
            BigDecimal taxableAmount,
            BigDecimal taxAmount,
            BigDecimal lineTotal
    ) {
        if (salesOrder.getStatus() != SalesOrderStatus.DRAFT) {
            throw new IllegalStateException("Only draft sales orders can be edited");
        }
        this.product = Objects.requireNonNull(product, "Product is required");
        this.productSkuSnapshot = Objects.requireNonNull(productSkuSnapshot);
        this.productNameSnapshot = Objects.requireNonNull(productNameSnapshot);
        this.productCategorySnapshot = Objects.requireNonNull(productCategorySnapshot);
        this.productDescriptionSnapshot = Objects.requireNonNull(productDescriptionSnapshot);
        this.productMaterialSnapshot = productMaterialSnapshot;
        this.productDimensionsSnapshot = productDimensionsSnapshot;
        this.productImageUrlSnapshot = productImageUrlSnapshot;
        if (quantityOrdered <= 0 || quantityFulfilled > quantityOrdered) {
            throw new IllegalArgumentException("Ordered quantity must cover fulfilled quantity");
        }
        this.quantityOrdered = quantityOrdered;
        this.unitPrice = Objects.requireNonNull(unitPrice);
        this.priceOverridden = priceOverridden;
        this.discountType = Objects.requireNonNull(discountType);
        this.discountValue = Objects.requireNonNull(discountValue);
        this.grossAmount = Objects.requireNonNull(grossAmount);
        this.discountAmount = Objects.requireNonNull(discountAmount);
        this.gstConfiguration = gstConfiguration;
        this.gstCodeSnapshot = gstCodeSnapshot;
        this.gstRate = Objects.requireNonNull(gstRate);
        this.taxableAmount = Objects.requireNonNull(taxableAmount);
        this.taxAmount = Objects.requireNonNull(taxAmount);
        this.lineTotal = Objects.requireNonNull(lineTotal);
    }

    public void recordFulfilment(long quantity) {
        if (salesOrder.getStatus() != SalesOrderStatus.CONFIRMED
                && salesOrder.getStatus() != SalesOrderStatus.PARTIALLY_FULFILLED) {
            throw new IllegalStateException(
                    "Only confirmed order items can have fulfilment recorded"
            );
        }
        if (quantity <= 0 || quantity > quantityOrdered - quantityFulfilled) {
            throw new IllegalArgumentException(
                    "Fulfilment quantity exceeds the remaining order quantity"
            );
        }
        quantityFulfilled = Math.addExact(quantityFulfilled, quantity);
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

    public Long getBranchId() {
        return branchId;
    }

    public Product getProduct() {
        return product;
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

    public long getQuantityOrdered() {
        return quantityOrdered;
    }

    public long getQuantityFulfilled() {
        return quantityFulfilled;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public boolean isPriceOverridden() {
        return priceOverridden;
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

    public GstConfiguration getGstConfiguration() {
        return gstConfiguration;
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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }
}
