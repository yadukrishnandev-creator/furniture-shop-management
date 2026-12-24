package com.furnitureshop.purchase;

import java.time.LocalDateTime;
import java.util.List;

public record PurchaseReceiptResponse(
        Long id,
        Long purchaseId,
        String idempotencyKey,
        String receivedBy,
        LocalDateTime receivedAt,
        String notes,
        List<PurchaseReceiptItemResponse> items
) {
    public static PurchaseReceiptResponse from(
            PurchaseReceipt receipt,
            List<PurchaseReceiptItem> items
    ) {
        return new PurchaseReceiptResponse(
                receipt.getId(),
                receipt.getPurchase().getId(),
                receipt.getIdempotencyKey(),
                receipt.getReceivedBy().getUsername(),
                receipt.getReceivedAt(),
                receipt.getNotes(),
                items.stream().map(PurchaseReceiptItemResponse::from).toList()
        );
    }
}
