package com.furnitureshop.inventory;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record InventoryMovementResponse(
        Long id,
        Long branchId,
        Long materialId,
        InventoryTransactionType transactionType,
        BigDecimal quantity,
        BigDecimal previousStock,
        BigDecimal newStock,
        InventoryReferenceType referenceType,
        Long referenceId,
        String reason,
        LocalDateTime createdAt
) {

    static InventoryMovementResponse from(InventoryTransaction transaction) {
        return new InventoryMovementResponse(
                transaction.getId(),
                transaction.getBranchId(),
                transaction.getMaterialId(),
                transaction.getTransactionType(),
                transaction.getQuantity(),
                transaction.getPreviousStock(),
                transaction.getNewStock(),
                transaction.getReferenceType(),
                transaction.getReferenceId(),
                transaction.getReason(),
                transaction.getCreatedAt()
        );
    }
}
