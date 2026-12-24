package com.furnitureshop.purchase;

import java.math.BigDecimal;

public record PurchaseReceiptItemResponse(
        Long id,
        Long purchaseItemId,
        BigDecimal quantityReceived
) {
    public static PurchaseReceiptItemResponse from(PurchaseReceiptItem item) {
        return new PurchaseReceiptItemResponse(
                item.getId(),
                item.getPurchaseItemId(),
                item.getQuantityReceived()
        );
    }
}
