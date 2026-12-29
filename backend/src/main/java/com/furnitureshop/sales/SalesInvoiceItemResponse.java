package com.furnitureshop.sales;

import java.math.BigDecimal;

public record SalesInvoiceItemResponse(
        Long id,
        Long salesOrderItemId,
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
        BigDecimal lineTotal
) {
    static SalesInvoiceItemResponse from(SalesInvoiceItem item) {
        return new SalesInvoiceItemResponse(
                item.getId(),
                item.getSalesOrderItemId(),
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
                item.getLineTotal()
        );
    }
}
