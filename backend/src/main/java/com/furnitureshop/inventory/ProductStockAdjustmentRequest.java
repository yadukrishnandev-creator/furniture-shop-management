package com.furnitureshop.inventory;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ProductStockAdjustmentRequest(
        @NotNull @Positive Long branchId,
        @NotNull @Positive Long productId,
        @NotNull Long quantityChange,
        @NotBlank String reason
) {
}