package com.furnitureshop.purchase;

import java.math.BigDecimal;

public record PurchaseItemResponse(
        Long id,
        Long materialId,
        BigDecimal quantityOrdered,
        BigDecimal quantityReceived,
        BigDecimal unitCost,
        BigDecimal lineTotal,
        Long version
) {
    public static PurchaseItemResponse from(PurchaseItem item) {
        return new PurchaseItemResponse(
                item.getId(),
                item.getMaterialId(),
                item.getQuantityOrdered(),
                item.getQuantityReceived(),
                item.getUnitCost(),
                item.getQuantityOrdered().multiply(item.getUnitCost()),
                item.getVersion()
        );
    }
}
