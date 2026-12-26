package com.furnitureshop.inventory;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ProductStockOutRequest(
        @NotNull @Positive Long branchId,
        @NotNull @Positive Long productId,
        @NotNull @Positive Long quantity,
        @NotNull ProductInventoryReferenceType referenceType,
        @NotNull @Positive Long referenceId
) {
}