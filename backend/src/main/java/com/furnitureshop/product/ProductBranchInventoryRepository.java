package com.furnitureshop.product;

import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProductBranchInventoryRepository
        extends JpaRepository<ProductBranchInventory, ProductBranchInventoryId> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select inventory
            from ProductBranchInventory inventory
            join fetch inventory.product
            join fetch inventory.branch
            where inventory.id.branchId = :branchId
              and inventory.id.productId = :productId
            """)
    Optional<ProductBranchInventory> findByBranchIdAndProductIdForUpdate(
            @Param("branchId") Long branchId,
            @Param("productId") Long productId
    );
}
