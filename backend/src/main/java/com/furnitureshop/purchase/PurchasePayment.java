package com.furnitureshop.purchase;

import com.furnitureshop.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "purchase_payments")
public class PurchasePayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_id", nullable = false)
    private Purchase purchase;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 30)
    private PaymentMethod paymentMethod;

    @Column(name = "payment_date", nullable = false)
    private LocalDateTime paymentDate;

    @Column(name = "reference_number", length = 100)
    private String referenceNumber;

    @Column(length = 1000)
    private String notes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    protected PurchasePayment() {
    }

    public PurchasePayment(
            Purchase purchase,
            BigDecimal amount,
            PaymentMethod paymentMethod,
            LocalDateTime paymentDate,
            String referenceNumber,
            String notes,
            User createdBy
    ) {
        this.purchase = Objects.requireNonNull(purchase, "Purchase is required");
        Objects.requireNonNull(amount, "Payment amount is required");
        Objects.requireNonNull(paymentMethod, "Payment method is required");
        Objects.requireNonNull(paymentDate, "Payment date is required");
        Objects.requireNonNull(createdBy, "Creating user is required");

        if (amount.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Payment amount must be greater than zero"
            );
        }

        if (amount.scale() > 2 || amount.precision() - amount.scale() > 12) {
            throw new IllegalArgumentException(
                    "Payment amount exceeds the supported precision or scale"
            );
        }

        if (referenceNumber != null && referenceNumber.length() > 100) {
            throw new IllegalArgumentException(
                    "Reference number cannot exceed 100 characters"
            );
        }

        if (notes != null && notes.length() > 1000) {
            throw new IllegalArgumentException(
                    "Notes cannot exceed 1000 characters"
            );
        }

        this.amount = amount;
        this.paymentMethod = paymentMethod;
        this.paymentDate = paymentDate;
        this.referenceNumber = referenceNumber;
        this.notes = notes;
        this.createdBy = createdBy;
    }

    public Long getId() {
        return id;
    }

    public Purchase getPurchase() {
        return purchase;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public LocalDateTime getPaymentDate() {
        return paymentDate;
    }

    public String getReferenceNumber() {
        return referenceNumber;
    }

    public String getNotes() {
        return notes;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
