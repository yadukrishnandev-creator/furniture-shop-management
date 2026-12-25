package com.furnitureshop.inventory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface InventoryTransactionRepository
        extends Repository<InventoryTransaction, Long> {

    InventoryTransaction saveAndFlush(InventoryTransaction transaction);

    boolean existsByReferenceTypeAndReferenceIdAndMaterialId(
            InventoryReferenceType referenceType,
            Long referenceId,
            Long materialId
    );

    Optional<InventoryTransaction> findByIdAndBranchId(Long id, Long branchId);

    List<InventoryTransaction> findByBranchIdOrderByCreatedAtDescIdDesc(Long branchId);

    List<InventoryTransaction> findByBranchIdAndMaterialIdOrderByCreatedAtDescIdDesc(
            Long branchId,
            Long materialId
    );

    @Query(
            value = """
                    select transaction
                    from InventoryTransaction transaction
                    where (:branchId is null or transaction.branchId = :branchId)
                      and (:materialId is null or transaction.materialId = :materialId)
                      and (:transactionType is null
                           or transaction.transactionType = :transactionType)
                      and (:fromDate is null or transaction.createdAt >= :fromDate)
                      and (:toDate is null or transaction.createdAt < :toDate)
                    """,
            countQuery = """
                    select count(transaction)
                    from InventoryTransaction transaction
                    where (:branchId is null or transaction.branchId = :branchId)
                      and (:materialId is null or transaction.materialId = :materialId)
                      and (:transactionType is null
                           or transaction.transactionType = :transactionType)
                      and (:fromDate is null or transaction.createdAt >= :fromDate)
                      and (:toDate is null or transaction.createdAt < :toDate)
                    """
    )
    Page<InventoryTransaction> search(
            @Param("branchId") Long branchId,
            @Param("materialId") Long materialId,
            @Param("transactionType") InventoryTransactionType transactionType,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            Pageable pageable
    );
}
