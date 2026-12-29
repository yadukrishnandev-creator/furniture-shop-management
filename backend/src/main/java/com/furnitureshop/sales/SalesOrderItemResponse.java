package com.furnitureshop.sales;

import java.math.BigDecimal;

public record SalesOrderItemResponse(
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
        boolean priceOverridden,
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
    static SalesOrderItemResponse from(SalesOrderItem item) {
        return new SalesOrderItemResponse(
                item.getId(),
                item.getProduct().getId(),
                item.getProductSkuSnapshot(),
                item.getProductNameSnapshot(),
                item.getProductCategorySnapshot(),
                item.getProductDescriptionSnapshot(),
                item.getProductMaterialSnapshot(),
                item.getProductDimensionsSnapshot(),
                item.getProductImageUrlSnapshot(),
                item.getQuantityOrdered(),
                item.getUnitPrice(),
                item.isPriceOverridden(),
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
