ALTER TABLE inventory_transactions
    DROP CHECK chk_inventory_transaction_type,
    ADD CONSTRAINT chk_inventory_transaction_type
        CHECK (transaction_type IN (
            'STOCK_IN',
            'STOCK_OUT',
            'RECEIPT',
            'ADJUSTMENT',
            'SALE',
            'RETURN',
            'OPENING_BALANCE',
            'TRANSFER_IN',
            'TRANSFER_OUT'
        ));

ALTER TABLE inventory_transactions
    DROP CHECK chk_inventory_transaction_reference,
    ADD CONSTRAINT chk_inventory_transaction_reference
        CHECK (reference_id IS NULL OR reference_type IS NOT NULL);

CREATE UNIQUE INDEX uk_inventory_transaction_reference_material
    ON inventory_transactions (reference_type, reference_id, material_id);
