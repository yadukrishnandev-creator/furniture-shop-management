package com.furnitureshop.product;

import java.time.LocalDateTime;

public record ProductBranchAssignmentResponse(
        Long branchId,
        Long productId,
        long quantity,
        Long version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    static ProductBranchAssignmentResponse from(ProductBranchInventory inventory) {
        return new ProductBranchAssignmentResponse(
                inventory.getId().getBranchId(),
                inventory.getId().getProductId(),
                inventory.getQuantity(),
                inventory.getVersion(),
                inventory.getCreatedAt(),
                inventory.getUpdatedAt()
        );
    }
}
