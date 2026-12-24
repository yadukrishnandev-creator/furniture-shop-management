package com.furnitureshop.purchase;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PurchaseReceiptRepository extends JpaRepository<PurchaseReceipt, Long> {

    Optional<PurchaseReceipt> findByIdempotencyKey(String idempotencyKey);

    List<PurchaseReceipt> findByPurchase_IdOrderByReceivedAtDesc(Long purchaseId);
}
