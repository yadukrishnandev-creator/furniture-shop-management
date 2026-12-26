package com.furnitureshop.inventory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface ProductInventoryTransactionRepository
        extends Repository<ProductInventoryTransaction, Long> {

    ProductInventoryTransaction saveAndFlush(ProductInventoryTransaction transaction);

    Optional<ProductInventoryTransaction> findById(Long id);

    Optional<ProductInventoryTransaction> findByBranchIdAndProductIdAndReferenceTypeAndReferenceId(
            Long branchId,
            Long productId,
            ProductInventoryReferenceType referenceType,
            Long referenceId
    );

    @EntityGraph(attributePaths = {"branch", "product", "createdBy"})
    @Query(
            value = """
                    select movement
                    from ProductInventoryTransaction movement
                    where movement.branchId = :branchId
                      and (:productId is null or movement.productId = :productId)
                      and (:transactionType is null
                           or movement.transactionType = :transactionType)
                      and (:fromDate is null or movement.createdAt >= :fromDate)
                      and (:toDate is null or movement.createdAt < :toDate)
                    """,
            countQuery = """
                    select count(movement)
                    from ProductInventoryTransaction movement
                    where movement.branchId = :branchId
                      and (:productId is null or movement.productId = :productId)
                      and (:transactionType is null
                           or movement.transactionType = :transactionType)
                      and (:fromDate is null or movement.createdAt >= :fromDate)
                      and (:toDate is null or movement.createdAt < :toDate)
                    """
    )
    Page<ProductInventoryTransaction> search(
            @Param("branchId") Long branchId,
            @Param("productId") Long productId,
            @Param("transactionType") ProductInventoryTransactionType transactionType,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            Pageable pageable
    );
}