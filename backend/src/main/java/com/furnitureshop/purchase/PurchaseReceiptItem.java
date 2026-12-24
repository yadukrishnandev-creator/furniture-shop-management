
package com.furnitureshop.purchase;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.Objects;

@Entity
@Table(name = "purchase_receipt_items")
public class PurchaseReceiptItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Writes receipt_id and purchase_id.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(
                    name = "receipt_id",
                    referencedColumnName = "id",
                    nullable = false
            ),
            @JoinColumn(
                    name = "purchase_id",
                    referencedColumnName = "purchase_id",
                    nullable = false
            )
    })
    private PurchaseReceipt receipt;

    // Read-only composite relationship.
    // purchase_id is written by the receipt relationship.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(
                    name = "purchase_item_id",
                    referencedColumnName = "id",
                    nullable = false,
                    insertable = false,
                    updatable = false
            ),
            @JoinColumn(
                    name = "purchase_id",
                    referencedColumnName = "purchase_id",
                    nullable = false,
                    insertable = false,
                    updatable = false
            )
    })
    private PurchaseItem purchaseItem;

    // Sole writer of purchase_item_id.
    @Column(name = "purchase_item_id", nullable = false)
    private Long purchaseItemId;

    @Column(
            name = "quantity_received",
            nullable = false,
            precision = 15,
            scale = 3
    )
    private BigDecimal quantityReceived;

    protected PurchaseReceiptItem() {
    }

    public PurchaseReceiptItem(
            PurchaseReceipt receipt,
            PurchaseItem purchaseItem,
            BigDecimal quantityReceived
    ) {
        Objects.requireNonNull(receipt, "Receipt must not be null");
        Objects.requireNonNull(purchaseItem, "Purchase item must not be null");
        Objects.requireNonNull(quantityReceived, "Quantity received must not be null");

        if (receipt.getPurchase() == null || purchaseItem.getPurchase() == null) {
            throw new IllegalArgumentException(
                    "Receipt and purchase item must reference a purchase"
            );
        }

        Long receiptPurchaseId = receipt.getPurchase().getId();
        Long itemPurchaseId = purchaseItem.getPurchase().getId();

        if (receiptPurchaseId == null || itemPurchaseId == null) {
            throw new IllegalArgumentException(
                    "Receipt and purchase item must belong to persisted records"
            );
        }

        if (!receiptPurchaseId.equals(itemPurchaseId)) {
            throw new IllegalArgumentException(
                    "Receipt and purchase item must belong to the same purchase"
            );
        }

        if (purchaseItem.getId() == null) {
            throw new IllegalArgumentException(
                    "Purchase item must be persisted before creating receipt items"
            );
        }

        if (quantityReceived.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Received quantity must be greater than zero"
            );
        }

        if (quantityReceived.scale() > 3
                || quantityReceived.precision() - quantityReceived.scale() > 12) {
            throw new IllegalArgumentException(
                    "Received quantity exceeds the supported precision or scale"
            );
        }

        this.receipt = receipt;
        this.purchaseItem = purchaseItem;
        this.purchaseItemId = purchaseItem.getId();
        this.quantityReceived = quantityReceived;
    }

    public Long getId() {
        return id;
    }

    public PurchaseReceipt getReceipt() {
        return receipt;
    }

    public PurchaseItem getPurchaseItem() {
        return purchaseItem;
    }

    public Long getPurchaseItemId() {
        return purchaseItemId;
    }

    public BigDecimal getQuantityReceived() {
        return quantityReceived;
    }
}
