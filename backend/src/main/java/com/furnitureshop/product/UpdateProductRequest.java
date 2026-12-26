package com.furnitureshop.product;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateProductRequest(
        @NotBlank(message = "SKU is required")
        @Size(max = 64, message = "SKU must not exceed 64 characters")
        @Pattern(
                regexp = "[A-Za-z0-9._-]+",
                message = "SKU may contain only letters, digits, dots, underscores and hyphens"
        )
        String sku,

        @NotBlank(message = "Product name is required")
        @Size(max = 120, message = "Product name must not exceed 120 characters")
        String name,

        @NotNull(message = "Product category is required")
        ProductCategory category,

        @NotBlank(message = "Description is required")
        @Size(max = 1000, message = "Description must not exceed 1000 characters")
        String description,

        @NotNull(message = "Cost price is required")
        @PositiveOrZero(message = "Cost price cannot be negative")
        @Digits(integer = 12, fraction = 2)
        BigDecimal costPrice,

        @NotNull(message = "Selling price is required")
        @Positive(message = "Selling price must be greater than zero")
        @Digits(integer = 12, fraction = 2)
        BigDecimal unitPrice,

        @Size(max = 2048, message = "Image URL must not exceed 2048 characters")
        String imageUrl,

        @Size(max = 255, message = "Material description must not exceed 255 characters")
        String material,

        @Size(max = 255, message = "Dimensions must not exceed 255 characters")
        String dimensions,

        @NotNull(message = "Active status is required")
        Boolean active,

        @NotNull(message = "Version is required")
        @PositiveOrZero(message = "Version cannot be negative")
        Long version
) {
}
