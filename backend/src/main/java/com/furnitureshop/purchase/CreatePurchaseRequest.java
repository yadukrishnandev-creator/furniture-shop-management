package com.furnitureshop.purchase;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreatePurchaseRequest(

        @NotNull(message = "Branch ID is required")
        @Positive(message = "Invalid branch ID")
        Long branchId,

        @NotNull(message = "Supplier ID is required")
        @Positive(message = "Invalid supplier ID")
        Long supplierId,

        LocalDate expectedDeliveryDate,

        @Size(max = 1000, message = "Notes must not exceed 1000 characters")
        String notes
) {
}
