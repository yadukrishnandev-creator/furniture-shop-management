package com.furnitureshop.inventory;

import java.time.LocalDateTime;

public record ProductInventoryMovementResponse(
        Long id,
        Long branchId,
        Long productId,
        String productName,
        ProductInventoryTransactionType transactionType,
        long quantity,
        long previousStock,
        long newStock,
        ProductInventoryReferenceType referenceType,
        Long referenceId,
        String reason,
        String createdBy,
        LocalDateTime createdAt
) {

    static ProductInventoryMovementResponse from(
            ProductInventoryTransaction movement
    ) {
        return new ProductInventoryMovementResponse(
                movement.getId(),
                movement.getBranchId(),
                movement.getProductId(),
                movement.getProduct().getName(),
                movement.getTransactionType(),
                movement.getQuantity(),
                movement.getPreviousStock(),
                movement.getNewStock(),
                movement.getReferenceType(),
                movement.getReferenceId(),
                movement.getReason(),
                movement.getCreatedBy().getUsername(),
                movement.getCreatedAt()
        );
    }
}
