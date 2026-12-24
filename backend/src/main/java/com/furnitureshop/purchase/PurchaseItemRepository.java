package com.furnitureshop.purchase;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PurchaseItemRepository extends JpaRepository<PurchaseItem, Long> {

    List<PurchaseItem> findByPurchase_IdOrderById(Long purchaseId);

    boolean existsByPurchase_IdAndMaterial_Id(Long purchaseId, Long materialId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select item
            from PurchaseItem item
            where item.id = :itemId
              and item.purchase.id = :purchaseId
            """)
    Optional<PurchaseItem> findByIdAndPurchaseIdForUpdate(
            @Param("itemId") Long itemId,
            @Param("purchaseId") Long purchaseId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select item
            from PurchaseItem item
            where item.purchase.id = :purchaseId
            order by item.id
            """)
    List<PurchaseItem> findAllByPurchaseIdForUpdate(
            @Param("purchaseId") Long purchaseId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select item
            from PurchaseItem item
            where item.purchase.id = :purchaseId
              and item.id in :itemIds
            order by item.id
            """)
    List<PurchaseItem> findAllByPurchaseIdAndIdsForUpdate(
            @Param("purchaseId") Long purchaseId,
            @Param("itemIds") List<Long> itemIds
    );
}
