package com.furnitureshop.purchase;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface PurchasePaymentRepository extends JpaRepository<PurchasePayment, Long> {

    List<PurchasePayment> findByPurchase_IdOrderByPaymentDateDesc(Long purchaseId);

    @Query("""
            select coalesce(sum(payment.amount), 0)
            from PurchasePayment payment
            where payment.purchase.id = :purchaseId
            """)
    BigDecimal sumAmountsByPurchaseId(@Param("purchaseId") Long purchaseId);
}
