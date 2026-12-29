package com.furnitureshop.sales;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record UpdateSalesOrderRequest(
        @Size(max = 1000) String notes,
        @NotNull @PositiveOrZero Long version
) {
}
