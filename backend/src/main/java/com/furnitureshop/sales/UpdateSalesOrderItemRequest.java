package com.furnitureshop.sales;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateSalesOrderItemRequest(
        @NotNull @Positive Long productId,
        @NotNull @Positive Long quantity,
        @Digits(integer = 12, fraction = 2)
        @DecimalMin(value = "0.01", message = "Override price must be greater than zero")
        BigDecimal unitPriceOverride,
        @NotNull SalesDiscountType discountType,
        @NotNull @Digits(integer = 12, fraction = 2)
        @DecimalMin("0.00") BigDecimal discountValue,
        @NotBlank @Size(max = 30) String gstCode,
        @NotNull @PositiveOrZero Long version
) {
}
