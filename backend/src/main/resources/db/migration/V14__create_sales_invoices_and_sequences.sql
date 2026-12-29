CREATE TABLE sales_invoice_sequences (
    branch_id BIGINT NOT NULL,
    fiscal_period VARCHAR(9) NOT NULL,
    last_sequence BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (branch_id, fiscal_period),
    CONSTRAINT fk_sales_invoice_sequence_branch
        FOREIGN KEY (branch_id) REFERENCES branches(id),
    CONSTRAINT chk_sales_invoice_sequence_period
        CHECK (fiscal_period REGEXP '^[0-9]{4}-[0-9]{2}$'),
    CONSTRAINT chk_sales_invoice_sequence_last
        CHECK (last_sequence >= 0)
) ENGINE=InnoDB;

CREATE TABLE sales_invoices (
    id BIGINT NOT NULL AUTO_INCREMENT,
    sales_order_id BIGINT NOT NULL,
    branch_id BIGINT NOT NULL,
    invoice_number VARCHAR(64) NOT NULL,
    fiscal_period VARCHAR(9) NOT NULL,
    sequence_number BIGINT NOT NULL,
    currency CHAR(3) NOT NULL DEFAULT 'INR',
    branch_code_snapshot VARCHAR(20) NOT NULL,
    branch_name_snapshot VARCHAR(120) NOT NULL,
    branch_address_snapshot VARCHAR(500) NOT NULL,
    customer_name_snapshot VARCHAR(120) NOT NULL,
    customer_phone_snapshot VARCHAR(15) NOT NULL,
    customer_email_snapshot VARCHAR(150) NULL,
    customer_address_snapshot VARCHAR(500) NOT NULL,
    subtotal DECIMAL(14,2) NOT NULL,
    discount_total DECIMAL(14,2) NOT NULL,
    tax_total DECIMAL(14,2) NOT NULL,
    grand_total DECIMAL(14,2) NOT NULL,
    issued_by BIGINT NOT NULL,
    issued_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_sales_invoice_number (invoice_number),
    UNIQUE KEY uk_sales_invoice_order (sales_order_id),
    UNIQUE KEY uk_sales_invoice_branch_period_sequence
        (branch_id, fiscal_period, sequence_number),
    UNIQUE KEY uk_sales_invoice_id_order_branch
        (id, sales_order_id, branch_id),
    CONSTRAINT fk_sales_invoice_order_branch
        FOREIGN KEY (sales_order_id, branch_id)
            REFERENCES sales_orders(id, branch_id),
    CONSTRAINT fk_sales_invoice_sequence
        FOREIGN KEY (branch_id, fiscal_period)
            REFERENCES sales_invoice_sequences(branch_id, fiscal_period),
    CONSTRAINT fk_sales_invoice_issued_by
        FOREIGN KEY (issued_by) REFERENCES users(id),
    CONSTRAINT chk_sales_invoice_sequence_number
        CHECK (sequence_number > 0),
    CONSTRAINT chk_sales_invoice_currency
        CHECK (currency = 'INR'),
    CONSTRAINT chk_sales_invoice_amounts
        CHECK (
            subtotal >= 0
            AND discount_total >= 0
            AND tax_total >= 0
            AND grand_total >= 0
        ),
    INDEX idx_sales_invoice_branch_issued
        (branch_id, issued_at, id)
) ENGINE=InnoDB;

CREATE TABLE sales_invoice_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    invoice_id BIGINT NOT NULL,
    sales_order_id BIGINT NOT NULL,
    sales_order_item_id BIGINT NOT NULL,
    branch_id BIGINT NOT NULL,
    product_sku_snapshot VARCHAR(64) NOT NULL,
    product_name_snapshot VARCHAR(120) NOT NULL,
    quantity BIGINT NOT NULL,
    unit_price DECIMAL(14,2) NOT NULL,
    discount_type VARCHAR(20) NOT NULL,
    discount_value DECIMAL(14,2) NOT NULL,
    gross_amount DECIMAL(14,2) NOT NULL,
    discount_amount DECIMAL(14,2) NOT NULL,
    gst_code_snapshot VARCHAR(30) NULL,
    gst_rate DECIMAL(5,2) NOT NULL,
    taxable_amount DECIMAL(14,2) NOT NULL,
    tax_amount DECIMAL(14,2) NOT NULL,
    line_total DECIMAL(14,2) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sales_invoice_item_id_order_branch
        (id, sales_order_id, branch_id),
    UNIQUE KEY uk_sales_invoice_item_order_line
        (invoice_id, sales_order_item_id),
    CONSTRAINT fk_sales_invoice_item_invoice
        FOREIGN KEY (invoice_id, sales_order_id, branch_id)
            REFERENCES sales_invoices(id, sales_order_id, branch_id),
    CONSTRAINT fk_sales_invoice_item_order_line
        FOREIGN KEY (sales_order_item_id, sales_order_id, branch_id)
            REFERENCES sales_order_items(id, sales_order_id, branch_id),
    CONSTRAINT chk_sales_invoice_item_quantity
        CHECK (quantity > 0),
    CONSTRAINT chk_sales_invoice_item_discount_type
        CHECK (discount_type IN ('NONE', 'FIXED', 'PERCENTAGE')),
    CONSTRAINT chk_sales_invoice_item_amounts
        CHECK (
            unit_price >= 0
            AND discount_value >= 0
            AND gross_amount >= 0
            AND discount_amount >= 0
            AND discount_amount <= gross_amount
            AND gst_rate >= 0
            AND gst_rate <= 100
            AND taxable_amount >= 0
            AND tax_amount >= 0
            AND line_total >= 0
        )
) ENGINE=InnoDB;

CREATE TRIGGER trg_sales_invoice_no_update
BEFORE UPDATE ON sales_invoices
FOR EACH ROW
SIGNAL SQLSTATE '45000'
    SET MESSAGE_TEXT = 'Issued sales invoices are immutable';

CREATE TRIGGER trg_sales_invoice_no_delete
BEFORE DELETE ON sales_invoices
FOR EACH ROW
SIGNAL SQLSTATE '45000'
    SET MESSAGE_TEXT = 'Issued sales invoices are permanent';

CREATE TRIGGER trg_sales_invoice_item_no_update
BEFORE UPDATE ON sales_invoice_items
FOR EACH ROW
SIGNAL SQLSTATE '45000'
    SET MESSAGE_TEXT = 'Issued sales invoice items are immutable';

CREATE TRIGGER trg_sales_invoice_item_no_delete
BEFORE DELETE ON sales_invoice_items
FOR EACH ROW
SIGNAL SQLSTATE '45000'
    SET MESSAGE_TEXT = 'Issued sales invoice items are permanent';
