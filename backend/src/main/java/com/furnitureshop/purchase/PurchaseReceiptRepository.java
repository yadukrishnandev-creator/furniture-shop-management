package com.furnitureshop.purchase;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PurchaseReceiptRepository extends JpaRepository<PurchaseReceipt, Long> {

    Optional<PurchaseReceipt> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select receipt
            from PurchaseReceipt receipt
            where receipt.idempotencyKey = :idempotencyKey
            """)
    Optional<PurchaseReceipt> findByIdempotencyKeyForUpdate(
            @Param("idempotencyKey") String idempotencyKey
    );

    List<PurchaseReceipt> findByPurchase_IdOrderByReceivedAtDesc(Long purchaseId);
}
