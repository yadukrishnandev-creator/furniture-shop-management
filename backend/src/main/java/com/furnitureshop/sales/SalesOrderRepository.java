package com.furnitureshop.sales;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface SalesOrderRepository extends JpaRepository<SalesOrder, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select salesOrder from SalesOrder salesOrder where salesOrder.id = :id")
    Optional<SalesOrder> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select salesOrder from SalesOrder salesOrder
            where salesOrder.id = :id and salesOrder.branchId = :branchId
            """)
    Optional<SalesOrder> findByIdAndBranchIdForUpdate(
            @Param("id") Long id,
            @Param("branchId") Long branchId
    );

    @Query("""
            select salesOrder from SalesOrder salesOrder
            where (:branchId is null or salesOrder.branchId = :branchId)
              and (:status is null or salesOrder.status = :status)
              and (:customerId is null or salesOrder.customerId = :customerId)
              and (:createdFrom is null or salesOrder.createdAt >= :createdFrom)
              and (:createdUntil is null or salesOrder.createdAt < :createdUntil)
            """)
    Page<SalesOrder> search(
            @Param("branchId") Long branchId,
            @Param("status") SalesOrderStatus status,
            @Param("customerId") Long customerId,
            @Param("createdFrom") LocalDateTime createdFrom,
            @Param("createdUntil") LocalDateTime createdUntil,
            Pageable pageable
    );

    Optional<SalesOrder> findByIdAndBranchId(Long id, Long branchId);
}
