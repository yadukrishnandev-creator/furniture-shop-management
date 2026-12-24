package com.furnitureshop.purchase;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PurchaseRepository extends JpaRepository<Purchase, Long> {

    Page<Purchase> findAllByBranch_Id(Long branchId, Pageable pageable);

    Optional<Purchase> findByIdAndBranch_Id(Long id, Long branchId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select purchase
            from Purchase purchase
            where purchase.id = :id
              and purchase.branch.id = :branchId
            """)
    Optional<Purchase> findByIdAndBranchIdForUpdate(
            @Param("id") Long id,
            @Param("branchId") Long branchId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select purchase from Purchase purchase where purchase.id = :id")
    Optional<Purchase> findByIdForUpdate(@Param("id") Long id);
}
