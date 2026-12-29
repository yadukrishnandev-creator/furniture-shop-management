CREATE TABLE sales_fulfilments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    sales_order_id BIGINT NOT NULL,
    branch_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'COMPLETED',
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    notes VARCHAR(1000) NULL,
    fulfilled_by BIGINT NOT NULL,
    fulfilled_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_sales_fulfilment_id_order_branch
        (id, sales_order_id, branch_id),
    UNIQUE KEY uk_sales_fulfilment_idempotency
        (sales_order_id, idempotency_key),
    CONSTRAINT fk_sales_fulfilment_order_branch
        FOREIGN KEY (sales_order_id, branch_id)
            REFERENCES sales_orders(id, branch_id),
    CONSTRAINT fk_sales_fulfilment_fulfilled_by
        FOREIGN KEY (fulfilled_by) REFERENCES users(id),
    CONSTRAINT chk_sales_fulfilment_status
        CHECK (status IN ('COMPLETED')),
    CONSTRAINT chk_sales_fulfilment_idempotency
        CHECK (
            CHAR_LENGTH(TRIM(idempotency_key)) > 0
            AND request_hash REGEXP '^[0-9a-fA-F]{64}$'
        ),
    INDEX idx_sales_fulfilment_order_branch_time
        (sales_order_id, branch_id, fulfilled_at, id)
) ENGINE=InnoDB;

CREATE TABLE sales_fulfilment_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    fulfilment_id BIGINT NOT NULL,
    sales_order_id BIGINT NOT NULL,
    sales_order_item_id BIGINT NOT NULL,
    branch_id BIGINT NOT NULL,
    quantity BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sales_fulfilment_item_id_order_branch
        (id, sales_order_id, branch_id),
    UNIQUE KEY uk_sales_fulfilment_item_line
        (fulfilment_id, sales_order_item_id),
    CONSTRAINT fk_sales_fulfilment_item_fulfilment
        FOREIGN KEY (fulfilment_id, sales_order_id, branch_id)
            REFERENCES sales_fulfilments(id, sales_order_id, branch_id),
    CONSTRAINT fk_sales_fulfilment_item_order_line
        FOREIGN KEY (sales_order_item_id, sales_order_id, branch_id)
            REFERENCES sales_order_items(id, sales_order_id, branch_id),
    CONSTRAINT chk_sales_fulfilment_item_quantity
        CHECK (quantity > 0),
    INDEX idx_sales_fulfilment_item_order_line
        (sales_order_id, sales_order_item_id)
) ENGINE=InnoDB;

CREATE TABLE sales_payments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    sales_order_id BIGINT NOT NULL,
    branch_id BIGINT NOT NULL,
    amount DECIMAL(14,2) NOT NULL,
    payment_method VARCHAR(30) NOT NULL,
    payment_date DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    reference_number VARCHAR(100) NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    notes VARCHAR(1000) NULL,
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_sales_payment_idempotency
        (sales_order_id, idempotency_key),
    CONSTRAINT fk_sales_payment_order_branch
        FOREIGN KEY (sales_order_id, branch_id)
            REFERENCES sales_orders(id, branch_id),
    CONSTRAINT fk_sales_payment_created_by
        FOREIGN KEY (created_by) REFERENCES users(id),
    CONSTRAINT chk_sales_payment_amount
        CHECK (amount > 0),
    CONSTRAINT chk_sales_payment_method
        CHECK (payment_method IN ('CASH', 'UPI', 'CARD', 'BANK_TRANSFER')),
    CONSTRAINT chk_sales_payment_idempotency
        CHECK (
            CHAR_LENGTH(TRIM(idempotency_key)) > 0
            AND request_hash REGEXP '^[0-9a-fA-F]{64}$'
        ),
    INDEX idx_sales_payment_order_branch_date
        (sales_order_id, branch_id, payment_date, id)
) ENGINE=InnoDB;

CREATE TRIGGER trg_sales_fulfilment_no_update
BEFORE UPDATE ON sales_fulfilments
FOR EACH ROW
SIGNAL SQLSTATE '45000'
    SET MESSAGE_TEXT = 'Sales fulfilment history is immutable';

CREATE TRIGGER trg_sales_fulfilment_no_delete
BEFORE DELETE ON sales_fulfilments
FOR EACH ROW
SIGNAL SQLSTATE '45000'
    SET MESSAGE_TEXT = 'Sales fulfilment history is immutable';

CREATE TRIGGER trg_sales_fulfilment_item_no_update
BEFORE UPDATE ON sales_fulfilment_items
FOR EACH ROW
SIGNAL SQLSTATE '45000'
    SET MESSAGE_TEXT = 'Sales fulfilment item history is immutable';

CREATE TRIGGER trg_sales_fulfilment_item_no_delete
BEFORE DELETE ON sales_fulfilment_items
FOR EACH ROW
SIGNAL SQLSTATE '45000'
    SET MESSAGE_TEXT = 'Sales fulfilment item history is immutable';

CREATE TRIGGER trg_sales_payment_no_update
BEFORE UPDATE ON sales_payments
FOR EACH ROW
SIGNAL SQLSTATE '45000'
    SET MESSAGE_TEXT = 'Sales payment history is immutable';

CREATE TRIGGER trg_sales_payment_no_delete
BEFORE DELETE ON sales_payments
FOR EACH ROW
SIGNAL SQLSTATE '45000'
    SET MESSAGE_TEXT = 'Sales payment history is immutable';
