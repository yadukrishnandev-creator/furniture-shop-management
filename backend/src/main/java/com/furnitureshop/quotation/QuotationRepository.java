
package com.furnitureshop.quotation;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface QuotationRepository extends JpaRepository<Quotation, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select quotation from Quotation quotation
            where quotation.id = :id
            """)
    Optional<Quotation> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select quotation from Quotation quotation
            where quotation.id = :id
              and quotation.branchId = :branchId
            """)
    Optional<Quotation> findByIdAndBranchIdForUpdate(
            @Param("id") Long id,
            @Param("branchId") Long branchId
    );

    Optional<Quotation> findByIdAndBranchId(Long id, Long branchId);

    boolean existsByBranchIdAndQuotationNumber(
            Long branchId,
            String quotationNumber
    );

    @Query("""
            select quotation from Quotation quotation
            where (:branchId is null or quotation.branchId = :branchId)
              and (:status is null or quotation.status = :status)
              and (:customerId is null or quotation.customerId = :customerId)
              and (:createdFrom is null or quotation.createdAt >= :createdFrom)
              and (:createdUntil is null or quotation.createdAt < :createdUntil)
            """)
    Page<Quotation> search(
            @Param("branchId") Long branchId,
            @Param("status") QuotationStatus status,
            @Param("customerId") Long customerId,
            @Param("createdFrom") LocalDateTime createdFrom,
            @Param("createdUntil") LocalDateTime createdUntil,
            Pageable pageable
    );
}
