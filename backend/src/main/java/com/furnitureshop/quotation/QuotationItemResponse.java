
package com.furnitureshop.quotation;

import com.furnitureshop.sales.SalesDiscountType;

import java.math.BigDecimal;

public record QuotationItemResponse(
        Long id,
        Long productId,
        String productSku,
        String productName,
        String productCategory,
        String productDescription,
        String productMaterial,
        String productDimensions,
        String productImageUrl,
        long quantity,
        BigDecimal unitPrice,
        SalesDiscountType discountType,
        BigDecimal discountValue,
        BigDecimal grossAmount,
        BigDecimal discountAmount,
        String gstCode,
        BigDecimal gstRate,
        BigDecimal taxableAmount,
        BigDecimal taxAmount,
        BigDecimal lineTotal,
        Long version
) {
    static QuotationItemResponse from(QuotationItem item) {
        return new QuotationItemResponse(
                item.getId(),
                item.getProduct().getId(),
                item.getProductSkuSnapshot(),
                item.getProductNameSnapshot(),
                item.getProductCategorySnapshot(),
                item.getProductDescriptionSnapshot(),
                item.getProductMaterialSnapshot(),
                item.getProductDimensionsSnapshot(),
                item.getProductImageUrlSnapshot(),
                item.getQuantity(),
                item.getUnitPrice(),
                item.getDiscountType(),
                item.getDiscountValue(),
                item.getGrossAmount(),
                item.getDiscountAmount(),
                item.getGstCodeSnapshot(),
                item.getGstRate(),
                item.getTaxableAmount(),
                item.getTaxAmount(),
                item.getLineTotal(),
                item.getVersion()
        );
    }
}
