CREATE TABLE product_inventory_transactions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    branch_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    transaction_type VARCHAR(20) NOT NULL,
    quantity BIGINT NOT NULL,
    previous_stock BIGINT NOT NULL,
    new_stock BIGINT NOT NULL,
    reference_type VARCHAR(30) NULL,
    reference_id BIGINT NULL,
    reason VARCHAR(1000) NULL,
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_product_inventory_transaction_inventory
        FOREIGN KEY (branch_id, product_id)
        REFERENCES product_branch_inventory(branch_id, product_id),
    CONSTRAINT fk_product_inventory_transaction_created_by
        FOREIGN KEY (created_by) REFERENCES users(id),
    CONSTRAINT uk_product_inventory_reference
        UNIQUE (branch_id, product_id, reference_type, reference_id),
    CONSTRAINT chk_product_inventory_transaction_type
        CHECK (transaction_type IN ('STOCK_IN', 'STOCK_OUT', 'ADJUSTMENT')),
    CONSTRAINT chk_product_inventory_reference_type
        CHECK (
            reference_type IS NULL
            OR reference_type IN (
                'PURCHASE_RECEIPT',
                'SALE',
                'MANUAL_RECEIPT',
                'MANUAL_ISSUE',
                'MANUAL_ADJUSTMENT',
                'TRANSFER',
                'CUSTOMER_RETURN'
            )
        ),
    CONSTRAINT chk_product_inventory_transaction_quantity
        CHECK (quantity > 0 AND previous_stock >= 0 AND new_stock >= 0),
    CONSTRAINT chk_product_inventory_transaction_reference
        CHECK (
            (transaction_type = 'ADJUSTMENT')
            OR (reference_type IS NOT NULL AND reference_id IS NOT NULL
                AND reference_id > 0)
        ),
    CONSTRAINT chk_product_inventory_transaction_adjustment_reason
        CHECK (
            transaction_type <> 'ADJUSTMENT'
            OR (reason IS NOT NULL AND CHAR_LENGTH(TRIM(reason)) > 0)
        ),
    INDEX idx_product_inventory_history
        (branch_id, product_id, created_at, id),
    INDEX idx_product_inventory_created_by (created_by)
) ENGINE=InnoDB;
