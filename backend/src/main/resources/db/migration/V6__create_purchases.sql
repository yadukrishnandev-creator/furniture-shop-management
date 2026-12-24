
ALTER TABLE suppliers
    ADD UNIQUE KEY uk_supplier_id_branch (id, branch_id);

ALTER TABLE materials
    ADD UNIQUE KEY uk_material_id_branch (id, branch_id);


CREATE TABLE purchases (
                           id BIGINT NOT NULL AUTO_INCREMENT,
                           branch_id BIGINT NOT NULL,
                           supplier_id BIGINT NOT NULL,
                           status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
                           expected_delivery_date DATE NULL,
                           notes VARCHAR(1000) NULL,
                           created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                           updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
                           created_by BIGINT NOT NULL,
                           updated_by BIGINT NOT NULL,
                           version BIGINT NOT NULL DEFAULT 0,
                           PRIMARY KEY (id),
                           UNIQUE KEY uk_purchase_id_branch (id, branch_id),
                           CONSTRAINT fk_purchase_branch
                               FOREIGN KEY (branch_id) REFERENCES branches(id),
                           CONSTRAINT fk_purchase_supplier_branch
                               FOREIGN KEY (supplier_id, branch_id)
                                   REFERENCES suppliers(id, branch_id),
                           CONSTRAINT fk_purchase_created_by
                               FOREIGN KEY (created_by) REFERENCES users(id),
                           CONSTRAINT fk_purchase_updated_by
                               FOREIGN KEY (updated_by) REFERENCES users(id),
                           CONSTRAINT chk_purchase_status
                               CHECK (status IN (
                                                 'DRAFT',
                                                 'ORDERED',
                                                 'PARTIALLY_RECEIVED',
                                                 'RECEIVED',
                                                 'CANCELLED'
                                   )),
                           INDEX idx_purchase_branch_status_created (branch_id, status, created_at),
                           INDEX idx_purchase_supplier_branch (supplier_id, branch_id)
) ENGINE=InnoDB;


CREATE TABLE purchase_items (
                                id BIGINT NOT NULL AUTO_INCREMENT,
                                purchase_id BIGINT NOT NULL,
                                branch_id BIGINT NOT NULL,
                                material_id BIGINT NOT NULL,
                                quantity_ordered DECIMAL(15,3) NOT NULL,
                                quantity_received DECIMAL(15,3) NOT NULL DEFAULT 0,
                                unit_cost DECIMAL(14,2) NOT NULL,
                                created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
                                version BIGINT NOT NULL DEFAULT 0,
                                PRIMARY KEY (id),
                                UNIQUE KEY uk_purchase_item_material (purchase_id, material_id),
                                UNIQUE KEY uk_purchase_item_id_purchase (id, purchase_id),
                                CONSTRAINT fk_purchase_item_purchase_branch
                                    FOREIGN KEY (purchase_id, branch_id)
                                        REFERENCES purchases(id, branch_id),
                                CONSTRAINT fk_purchase_item_material_branch
                                    FOREIGN KEY (material_id, branch_id)
                                        REFERENCES materials(id, branch_id),
                                CONSTRAINT chk_purchase_item_ordered_quantity
                                    CHECK (quantity_ordered > 0),
                                CONSTRAINT chk_purchase_item_received_quantity
                                    CHECK (
                                        quantity_received >= 0
                                            AND quantity_received <= quantity_ordered
                                        ),
                                CONSTRAINT chk_purchase_item_unit_cost
                                    CHECK (unit_cost >= 0),
                                INDEX idx_purchase_item_material_branch (material_id, branch_id)
) ENGINE=InnoDB;


CREATE TABLE purchase_receipts (
                                   id BIGINT NOT NULL AUTO_INCREMENT,
                                   purchase_id BIGINT NOT NULL,
                                   idempotency_key VARCHAR(100) NOT NULL,
                                   request_hash CHAR(64) NOT NULL,
                                   received_by BIGINT NOT NULL,
                                   received_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                   notes VARCHAR(1000) NULL,
                                   PRIMARY KEY (id),
                                   UNIQUE KEY uk_purchase_receipt_idempotency_key (idempotency_key),
                                   UNIQUE KEY uk_purchase_receipt_id_purchase (id, purchase_id),
                                   CONSTRAINT fk_purchase_receipt_purchase
                                       FOREIGN KEY (purchase_id) REFERENCES purchases(id),
                                   CONSTRAINT fk_purchase_receipt_received_by
                                       FOREIGN KEY (received_by) REFERENCES users(id),
                                   INDEX idx_purchase_receipt_purchase_received (purchase_id, received_at)
) ENGINE=InnoDB;


CREATE TABLE purchase_receipt_items (
                                        id BIGINT NOT NULL AUTO_INCREMENT,
                                        receipt_id BIGINT NOT NULL,
                                        purchase_id BIGINT NOT NULL,
                                        purchase_item_id BIGINT NOT NULL,
                                        quantity_received DECIMAL(15,3) NOT NULL,
                                        PRIMARY KEY (id),
                                        UNIQUE KEY uk_purchase_receipt_item (receipt_id, purchase_item_id),
                                        CONSTRAINT fk_purchase_receipt_item_receipt_purchase
                                            FOREIGN KEY (receipt_id, purchase_id)
                                                REFERENCES purchase_receipts(id, purchase_id),
                                        CONSTRAINT fk_purchase_receipt_item_item_purchase
                                            FOREIGN KEY (purchase_item_id, purchase_id)
                                                REFERENCES purchase_items(id, purchase_id),
                                        CONSTRAINT chk_purchase_receipt_item_quantity
                                            CHECK (quantity_received > 0),
                                        INDEX idx_purchase_receipt_item_receipt_purchase
                                            (receipt_id, purchase_id),
                                        INDEX idx_purchase_receipt_item_item_purchase
                                            (purchase_item_id, purchase_id)
) ENGINE=InnoDB;


CREATE TABLE purchase_payments (
                                   id BIGINT NOT NULL AUTO_INCREMENT,
                                   purchase_id BIGINT NOT NULL,
                                   amount DECIMAL(14,2) NOT NULL,
                                   payment_method VARCHAR(30) NOT NULL,
                                   payment_date DATETIME(6) NOT NULL,
                                   reference_number VARCHAR(100) NULL,
                                   notes VARCHAR(1000) NULL,
                                   created_by BIGINT NOT NULL,
                                   created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                   PRIMARY KEY (id),
                                   CONSTRAINT fk_purchase_payment_purchase
                                       FOREIGN KEY (purchase_id) REFERENCES purchases(id),
                                   CONSTRAINT fk_purchase_payment_created_by
                                       FOREIGN KEY (created_by) REFERENCES users(id),
                                   CONSTRAINT chk_purchase_payment_amount
                                       CHECK (amount > 0),
                                   CONSTRAINT chk_purchase_payment_method
                                       CHECK (payment_method IN (
                                                                 'CASH',
                                                                 'UPI',
                                                                 'BANK_TRANSFER',
                                                                 'CARD',
                                                                 'CHEQUE',
                                                                 'OTHER'
                                           )),
                                   INDEX idx_purchase_payment_purchase_date (purchase_id, payment_date)
) ENGINE=InnoDB;
