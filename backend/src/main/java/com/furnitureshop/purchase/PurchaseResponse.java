package com.furnitureshop.purchase;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record PurchaseResponse(
        Long id,
        Long branchId,
        Long supplierId,
        PurchaseStatus status,
        LocalDate expectedDeliveryDate,
        String notes,
        List<PurchaseItemResponse> items,
        BigDecimal total,
        String createdBy,
        String updatedBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long version
) {
    public static PurchaseResponse from(
            Purchase purchase,
            List<PurchaseItem> items
    ) {
        List<PurchaseItemResponse> itemResponses = items.stream()
                .map(PurchaseItemResponse::from)
                .toList();
        BigDecimal total = items.stream()
                .map(item -> item.getQuantityOrdered().multiply(item.getUnitCost()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new PurchaseResponse(
                purchase.getId(),
                purchase.getBranch().getId(),
                purchase.getSupplier().getId(),
                purchase.getStatus(),
                purchase.getExpectedDeliveryDate(),
                purchase.getNotes(),
                itemResponses,
                total,
                purchase.getCreatedBy().getUsername(),
                purchase.getUpdatedBy().getUsername(),
                purchase.getCreatedAt(),
                purchase.getUpdatedAt(),
                purchase.getVersion()
        );
    }
}
