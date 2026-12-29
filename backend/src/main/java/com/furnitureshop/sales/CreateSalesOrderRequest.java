package com.furnitureshop.sales;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateSalesOrderRequest(
        @NotNull @Positive Long branchId,
        @NotNull @Positive Long customerId,
        @Size(max = 1000) String notes
) {
}
