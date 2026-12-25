package com.furnitureshop.inventory;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record InventoryAdjustmentRequest(
        @NotNull
        @Positive
        Long branchId,

        @NotNull
        @Positive
        Long materialId,

        @NotNull
        @Digits(integer = 12, fraction = 3)
        BigDecimal quantityChange,

        @NotBlank
        @Size(max = 1000)
        String reason
) {
}
