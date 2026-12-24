package com.furnitureshop.purchase;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdatePurchaseRequest(

        @Positive(message = "Invalid supplier ID")
        Long supplierId,

        LocalDate expectedDeliveryDate,

        @Size(max = 1000, message = "Notes must not exceed 1000 characters")
        String notes,

        @NotNull(message = "Version is required")
        @PositiveOrZero(message = "Version cannot be negative")
        Long version
) {
}
