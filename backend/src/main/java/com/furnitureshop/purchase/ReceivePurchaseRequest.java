package com.furnitureshop.purchase;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ReceivePurchaseRequest(

        @NotBlank(message = "Idempotency key is required")
        @Size(max = 100, message = "Idempotency key must not exceed 100 characters")
        String idempotencyKey,

        @Size(max = 1000, message = "Notes must not exceed 1000 characters")
        String notes,

        @NotEmpty(message = "At least one receipt item is required")
        List<@Valid ReceivePurchaseItemRequest> items
) {
}
