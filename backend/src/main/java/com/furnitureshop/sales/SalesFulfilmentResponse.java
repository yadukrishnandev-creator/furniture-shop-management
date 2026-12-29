package com.furnitureshop.sales;

import java.time.LocalDateTime;
import java.util.List;

public record SalesFulfilmentResponse(
        Long id,
        Long salesOrderId,
        Long branchId,
        SalesFulfilmentStatus status,
        String idempotencyKey,
        String notes,
        String fulfilledBy,
        LocalDateTime fulfilledAt,
        List<SalesFulfilmentItemResponse> items
) {
    static SalesFulfilmentResponse from(
            SalesFulfilment fulfilment,
            List<SalesFulfilmentItem> items
    ) {
        return new SalesFulfilmentResponse(
                fulfilment.getId(),
                fulfilment.getSalesOrderId(),
                fulfilment.getBranchId(),
                fulfilment.getStatus(),
                fulfilment.getIdempotencyKey(),
                fulfilment.getNotes(),
                fulfilment.getFulfilledBy().getUsername(),
                fulfilment.getFulfilledAt(),
                items.stream().map(SalesFulfilmentItemResponse::from).toList()
        );
    }
}
