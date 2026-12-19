package com.furnitureshop.material;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MaterialRepository
        extends JpaRepository<Material, Long> {

    List<Material> findByBranch_Id(Long branchId);

    Optional<Material> findByIdAndBranch_Id(
            Long id,
            Long branchId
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