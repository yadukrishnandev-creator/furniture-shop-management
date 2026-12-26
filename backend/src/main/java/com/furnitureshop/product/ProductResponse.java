package com.furnitureshop.product;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductResponse(
        Long id,
        String sku,
        String name,
        ProductCategory category,
        String description,
        BigDecimal costPrice,
        BigDecimal unitPrice,
        String imageUrl,
        String material,
        String dimensions,
        boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String createdBy,
        String updatedBy,
        Long version,
        Long branchId,
        Long branchQuantity
) {
}
