package com.furnitureshop.purchase;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record ReceivePurchaseItemRequest(

        @NotNull(message = "Purchase item ID is required")
        @Positive(message = "Invalid purchase item ID")
        Long purchaseItemId,

        @NotNull(message = "Received quantity is required")
        @Positive(message = "Received quantity must be greater than zero")
        @Digits(integer = 12, fraction = 3)
        BigDecimal quantityReceived
) {
}
