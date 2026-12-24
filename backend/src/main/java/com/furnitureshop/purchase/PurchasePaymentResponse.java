package com.furnitureshop.purchase;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PurchasePaymentResponse(
        Long id,
        Long purchaseId,
        BigDecimal amount,
        PaymentMethod paymentMethod,
        LocalDateTime paymentDate,
        String referenceNumber,
        String notes,
        String createdBy,
        LocalDateTime createdAt
) {
    public static PurchasePaymentResponse from(PurchasePayment payment) {
        return new PurchasePaymentResponse(
                payment.getId(),
                payment.getPurchase().getId(),
                payment.getAmount(),
                payment.getPaymentMethod(),
                payment.getPaymentDate(),
                payment.getReferenceNumber(),
                payment.getNotes(),
                payment.getCreatedBy().getUsername(),
                payment.getCreatedAt()
        );
    }
}
