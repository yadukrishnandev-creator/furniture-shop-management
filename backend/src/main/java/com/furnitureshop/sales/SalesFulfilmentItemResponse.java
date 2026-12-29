package com.furnitureshop.sales;

public record SalesFulfilmentItemResponse(
        Long id,
        Long salesOrderItemId,
        long quantity
) {
    static SalesFulfilmentItemResponse from(SalesFulfilmentItem item) {
        return new SalesFulfilmentItemResponse(
                item.getId(),
                item.getSalesOrderItemId(),
                item.getQuantity()
        );
    }
}
