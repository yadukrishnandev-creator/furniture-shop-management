package com.furnitureshop.inventory;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record MaterialIssueRequest(
        @NotNull
        @Positive
        Long branchId,

        @NotNull
        @Positive
        Long materialId,

        @NotNull
        @Positive
        @Digits(integer = 12, fraction = 3)
        BigDecimal quantity
) {
}
