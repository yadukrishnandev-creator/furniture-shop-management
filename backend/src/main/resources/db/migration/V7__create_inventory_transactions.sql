ALTER TABLE materials
    ADD COLUMN reorder_level DECIMAL(15,3) NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_material_reorder_level
        CHECK (reorder_level >= 0);

CREATE TABLE inventory_transactions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    branch_id BIGINT NOT NULL,
    material_id BIGINT NOT NULL,
    transaction_type VARCHAR(30) NOT NULL,
    quantity DECIMAL(15,3) NOT NULL,
    previous_stock DECIMAL(15,3) NOT NULL,
    new_stock DECIMAL(15,3) NOT NULL,
    reference_type VARCHAR(30) NULL,
    reference_id BIGINT NULL,
    reason VARCHAR(1000) NULL,
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_inventory_transaction_branch
        FOREIGN KEY (branch_id) REFERENCES branches(id),
    CONSTRAINT fk_inventory_transaction_material_branch
        FOREIGN KEY (material_id, branch_id)
            REFERENCES materials(id, branch_id),
    CONSTRAINT fk_inventory_transaction_created_by
        FOREIGN KEY (created_by) REFERENCES users(id),
    CONSTRAINT chk_inventory_transaction_type
        CHECK (transaction_type IN (
            'RECEIPT',
            'ADJUSTMENT',
            'SALE',
            'RETURN',
            'OPENING_BALANCE',
            'TRANSFER_IN',
            'TRANSFER_OUT'
        )),
    CONSTRAINT chk_inventory_transaction_reference_type
        CHECK (
            reference_type IS NULL
                OR reference_type IN (
                    'PURCHASE_RECEIPT',
                    'MANUAL_ADJUSTMENT',
                    'SALE',
                    'CUSTOMER_RETURN',
                    'OPENING_BALANCE',
                    'STOCK_TRANSFER'
                )
        ),
    CONSTRAINT chk_inventory_transaction_quantity
        CHECK (quantity > 0),
    CONSTRAINT chk_inventory_transaction_stock
        CHECK (previous_stock >= 0 AND new_stock >= 0),
    CONSTRAINT chk_inventory_transaction_reference
        CHECK (
            (reference_type IS NULL AND reference_id IS NULL)
                OR (reference_type IS NOT NULL AND reference_id IS NOT NULL)
        ),
    INDEX idx_inventory_transaction_branch_created
        (branch_id, created_at, id),
    INDEX idx_inventory_transaction_branch_material_created
        (branch_id, material_id, created_at, id),
    INDEX idx_inventory_transaction_reference
        (reference_type, reference_id)
) ENGINE=InnoDB;
