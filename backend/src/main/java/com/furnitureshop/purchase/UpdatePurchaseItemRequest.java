package com.furnitureshop.purchase;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record UpdatePurchaseItemRequest(

        @NotNull(message = "Ordered quantity is required")
        @Positive(message = "Ordered quantity must be greater than zero")
        @Digits(integer = 12, fraction = 3)
        BigDecimal quantityOrdered,

        @NotNull(message = "Unit cost is required")
        @Positive(message = "Unit cost must be greater than zero")
        @Digits(integer = 12, fraction = 2)
        BigDecimal unitCost,

        @NotNull(message = "Version is required")
        @PositiveOrZero(message = "Version cannot be negative")
        Long version
) {
}
