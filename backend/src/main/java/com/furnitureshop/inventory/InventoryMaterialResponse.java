package com.furnitureshop.inventory;

import java.math.BigDecimal;

public record InventoryMaterialResponse(
        Long materialId,
        String name,
        String brand,
        String specification,
        String unit,
        BigDecimal stock,
        BigDecimal reorderLevel,
        Long branchId,
        String branchCode,
        String branchName
) {
}
