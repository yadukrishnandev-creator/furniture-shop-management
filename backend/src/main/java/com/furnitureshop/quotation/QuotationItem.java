
package com.furnitureshop.quotation;

import com.furnitureshop.product.Product;
import com.furnitureshop.sales.GstConfiguration;
import com.furnitureshop.sales.SalesDiscountType;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "quotation_items")
public class QuotationItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(
                    name = "quotation_id",
                    referencedColumnName = "id",
                    insertable = false,
                    updatable = false
            ),
            @JoinColumn(
                    name = "branch_id",
                    referencedColumnName = "branch_id",
                    insertable = false,
                    updatable = false
            )
    })
    private Quotation quotation;

    @Column(name = "quotation_id", nullable = false)
    private Long quotationId;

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

    protected QuotationItem() {
    }

    public QuotationItem(
            Quotation quotation,
            Product product,
            String sku,
            String name,
            String category,
            String description,
            String material,
            String dimensions,
            String imageUrl,
            long quantity,
            BigDecimal unitPrice,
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
        this.quotation = Objects.requireNonNull(quotation);
        this.quotationId = Objects.requireNonNull(quotation.getId());
        this.branchId = Objects.requireNonNull(quotation.getBranchId());
        this.product = Objects.requireNonNull(product);

        this.productSkuSnapshot = Objects.requireNonNull(sku);
        this.productNameSnapshot = Objects.requireNonNull(name);
        this.productCategorySnapshot = Objects.requireNonNull(category);
        this.productDescriptionSnapshot = Objects.requireNonNull(description);
        this.productMaterialSnapshot = material;
        this.productDimensionsSnapshot = dimensions;
        this.productImageUrlSnapshot = imageUrl;

        if (quantity <= 0) {
            throw new IllegalArgumentException(
                    "Quantity must be greater than zero"
            );
        }

        this.quantity = quantity;
        this.unitPrice = Objects.requireNonNull(unitPrice);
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

    // Updates an existing quotation item while the quotation is DRAFT.
    public void updateDraftDetails(
            Product product,
            String sku,
            String name,
            String category,
            String description,
            String material,
            String dimensions,
            String imageUrl,
            long quantity,
            BigDecimal unitPrice,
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
        if (quotation.getStatus() != QuotationStatus.DRAFT) {
            throw new IllegalStateException(
                    "Only draft quotation items can be edited"
            );
        }

        if (quantity <= 0) {
            throw new IllegalArgumentException(
                    "Quantity must be greater than zero"
            );
        }

        this.product = Objects.requireNonNull(product);
        this.productSkuSnapshot = Objects.requireNonNull(sku);
        this.productNameSnapshot = Objects.requireNonNull(name);
        this.productCategorySnapshot = Objects.requireNonNull(category);
        this.productDescriptionSnapshot = Objects.requireNonNull(description);
        this.productMaterialSnapshot = material;
        this.productDimensionsSnapshot = dimensions;
        this.productImageUrlSnapshot = imageUrl;

        this.quantity = quantity;
        this.unitPrice = Objects.requireNonNull(unitPrice);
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

    public Long getId() {
        return id;
    }

    public Quotation getQuotation() {
        return quotation;
    }

    public Long getQuotationId() {
        return quotationId;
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
