package com.furnitureshop.purchase;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PurchaseReceiptItemRepository
        extends JpaRepository<PurchaseReceiptItem, Long> {

    List<PurchaseReceiptItem> findByReceipt_IdOrderById(Long receiptId);
}
