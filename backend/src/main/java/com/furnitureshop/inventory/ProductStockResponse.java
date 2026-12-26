package com.furnitureshop.inventory;

import com.furnitureshop.product.ProductBranchInventory;
import com.furnitureshop.product.ProductCategory;

public record ProductStockResponse(
        Long branchId,
        String branchCode,
        String branchName,
        Long productId,
        String sku,
        String name,
        ProductCategory category,
        long quantity,
        boolean active
) {

    static ProductStockResponse from(ProductBranchInventory inventory) {
        return new ProductStockResponse(
                inventory.getBranch().getId(),
                inventory.getBranch().getCode(),
                inventory.getBranch().getName(),
                inventory.getProduct().getId(),
                inventory.getProduct().getSku(),
                inventory.getProduct().getName(),
                inventory.getProduct().getCategory(),
                inventory.getQuantity(),
                inventory.getProduct().isActive()
        );
    }
}