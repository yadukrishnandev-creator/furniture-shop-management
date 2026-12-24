package com.furnitureshop.purchase;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CreatePurchasePaymentRequest(

        @NotNull(message = "Payment amount is required")
        @Positive(message = "Payment amount must be greater than zero")
        @Digits(integer = 12, fraction = 2)
        BigDecimal amount,

        @NotNull(message = "Payment method is required")
        PaymentMethod paymentMethod,

        @NotNull(message = "Payment date is required")
        LocalDateTime paymentDate,

        @Size(max = 100, message = "Reference number must not exceed 100 characters")
        String referenceNumber,

        @Size(max = 1000, message = "Notes must not exceed 1000 characters")
        String notes
) {
}
