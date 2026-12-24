package com.furnitureshop.material;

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