package com.furnitureshop.material;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CreateMaterialRequest(

        @NotBlank(message = "Material name is required")
        @Size(max = 120, message = "Name must not exceed 120 characters")
        String name,

        @NotBlank(message = "Brand is required")
        @Size(max = 100, message = "Brand must not exceed 100 characters")
        String brand,

        @NotBlank(message = "Specification is required")
        @Size(max = 255, message = "Specification must not exceed 255 characters")
        String specification,

        @NotBlank(message = "Unit is required")
        @Size(max = 30, message = "Unit must not exceed 30 characters")
        String unit,

        @NotNull(message = "Price is required")
        @Positive(message = "Price must be greater than zero")
        @Digits(integer = 12, fraction = 2)
        BigDecimal price,

        @NotNull(message = "Stock is required")
        @PositiveOrZero(message = "Stock cannot be negative")
        @Digits(integer = 12, fraction = 3)
        BigDecimal stock,

        @NotNull(message = "Branch ID is required")
        @Positive(message = "Invalid branch ID")
        Long branchId

) {
}