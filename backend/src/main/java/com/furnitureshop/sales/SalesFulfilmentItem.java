package com.furnitureshop.sales;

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
import org.hibernate.annotations.Immutable;

import java.util.Objects;

@Entity
@Immutable
@Table(name = "sales_fulfilment_items")
public class SalesFulfilmentItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(
                    name = "fulfilment_id",
                    referencedColumnName = "id",
                    nullable = false,
                    insertable = false,
                    updatable = false
            ),
            @JoinColumn(
                    name = "sales_order_id",
                    referencedColumnName = "sales_order_id",
                    nullable = false,
                    insertable = false,
                    updatable = false
            ),
            @JoinColumn(
                    name = "branch_id",
                    referencedColumnName = "branch_id",
                    nullable = false,
                    insertable = false,
                    updatable = false
            )
    })
    private SalesFulfilment fulfilment;

    @Column(name = "fulfilment_id", nullable = false)
    private Long fulfilmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(
                    name = "sales_order_item_id",
                    referencedColumnName = "id",
                    nullable = false,
                    insertable = false,
                    updatable = false
            ),
            @JoinColumn(
                    name = "sales_order_id",
                    referencedColumnName = "sales_order_id",
                    nullable = false,
                    insertable = false,
                    updatable = false
            ),
            @JoinColumn(
                    name = "branch_id",
                    referencedColumnName = "branch_id",
                    nullable = false,
                    insertable = false,
                    updatable = false
            )
    })
    private SalesOrderItem salesOrderItem;

    @Column(name = "sales_order_id", nullable = false)
    private Long salesOrderId;

    @Column(name = "sales_order_item_id", nullable = false)
    private Long salesOrderItemId;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(nullable = false)
    private long quantity;

    protected SalesFulfilmentItem() {
    }

    public SalesFulfilmentItem(
            SalesFulfilment fulfilment,
            SalesOrderItem salesOrderItem,
            long quantity
    ) {
        this.fulfilment = Objects.requireNonNull(fulfilment, "Fulfilment is required");
        this.fulfilmentId = Objects.requireNonNull(
                fulfilment.getId(),
                "Fulfilment must be persisted"
        );
        this.salesOrderItem = Objects.requireNonNull(
                salesOrderItem,
                "Sales order item is required"
        );
        this.salesOrderItemId = Objects.requireNonNull(
                salesOrderItem.getId(),
                "Sales order item must be persisted"
        );
        if (!Objects.equals(fulfilment.getSalesOrderId(), salesOrderItem.getSalesOrderId())
                || !Objects.equals(fulfilment.getBranchId(), salesOrderItem.getBranchId())) {
            throw new IllegalArgumentException(
                    "Fulfilment and order item must belong to the same order and branch"
            );
        }
        this.salesOrderId = fulfilment.getSalesOrderId();
        this.branchId = fulfilment.getBranchId();
        this.quantity = quantity;
    }

    public Long getId() {
        return id;
    }

    public SalesFulfilment getFulfilment() {
        return fulfilment;
    }

    public Long getFulfilmentId() {
        return fulfilmentId;
    }

    public SalesOrderItem getSalesOrderItem() {
        return salesOrderItem;
    }

    public Long getSalesOrderId() {
        return salesOrderId;
    }

    public Long getSalesOrderItemId() {
        return salesOrderItemId;
    }

    public Long getBranchId() {
        return branchId;
    }

    public long getQuantity() {
        return quantity;
    }
}
