package com.furnitureshop.material;

import com.furnitureshop.inventory.InventoryMaterialResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface MaterialRepository
        extends JpaRepository<Material, Long> {

    List<Material> findByBranch_Id(Long branchId);

    Optional<Material> findByIdAndBranch_Id(
            Long id,
            Long branchId
    );

    @Query(
            value = """
                    select new com.furnitureshop.inventory.InventoryMaterialResponse(
                        material.id,
                        material.name,
                        material.brand,
                        material.specification,
                        material.unit,
                        material.stock,
                        material.reorderLevel,
                        branch.id,
                        branch.code,
                        branch.name
                    )
                    from Material material
                    join material.branch branch
                    where branch.active = true
                      and (:branchId is null or branch.id = :branchId)
                      and (:lowStockOnly = false or material.stock <= material.reorderLevel)
                    """,
            countQuery = """
                    select count(material)
                    from Material material
                    join material.branch branch
                    where branch.active = true
                      and (:branchId is null or branch.id = :branchId)
                      and (:lowStockOnly = false or material.stock <= material.reorderLevel)
                    """
    )
    Page<InventoryMaterialResponse> findInventory(
            @Param("branchId") Long branchId,
            @Param("lowStockOnly") boolean lowStockOnly,
            Pageable pageable
    );

    @Query("""
            select new com.furnitureshop.inventory.InventoryMaterialResponse(
                material.id,
                material.name,
                material.brand,
                material.specification,
                material.unit,
                material.stock,
                material.reorderLevel,
                branch.id,
                branch.code,
                branch.name
            )
            from Material material
            join material.branch branch
            where material.id = :materialId
              and branch.active = true
            """)
    Optional<InventoryMaterialResponse> findInventoryById(
            @Param("materialId") Long materialId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select material
            from Material material
            where material.id = :id
              and material.branch.id = :branchId
            """)
    Optional<Material> findByIdAndBranchIdForUpdate(
            @Param("id") Long id,
            @Param("branchId") Long branchId
    );

    boolean existsByBranch_IdAndNameAndBrandAndSpecificationAndUnit(
            Long branchId,
            String name,
            String brand,
            String specification,
            String unit
    );

    boolean existsByBranch_IdAndNameAndBrandAndSpecificationAndUnitAndIdNot(
            Long branchId,
            String name,
            String brand,
            String specification,
            String unit,
            Long id
    );
}