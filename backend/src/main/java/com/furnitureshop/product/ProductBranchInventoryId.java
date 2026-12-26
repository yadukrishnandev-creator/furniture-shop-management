package com.furnitureshop.product;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class ProductBranchInventoryId implements Serializable {

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    protected ProductBranchInventoryId() {
    }

    public ProductBranchInventoryId(Long branchId, Long productId) {
        this.branchId = branchId;
        this.productId = productId;
    }

    public Long getBranchId() {
        return branchId;
    }

    public Long getProductId() {
        return productId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ProductBranchInventoryId that)) {
            return false;
        }
        return Objects.equals(branchId, that.branchId)
                && Objects.equals(productId, that.productId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(branchId, productId);
    }
}
