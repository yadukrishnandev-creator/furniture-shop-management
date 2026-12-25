ALTER TABLE inventory_transactions
    ADD CONSTRAINT chk_inventory_adjustment_reason
        CHECK (
            transaction_type <> 'ADJUSTMENT'
                OR (
                    reason IS NOT NULL
                        AND CHAR_LENGTH(TRIM(reason)) > 0
                )
        );
