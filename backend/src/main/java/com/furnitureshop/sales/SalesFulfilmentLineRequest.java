package com.furnitureshop.sales;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SalesFulfilmentLineRequest(
        @NotNull @Positive Long salesOrderItemId,
        @NotNull @Positive Long quantity
) {
}
