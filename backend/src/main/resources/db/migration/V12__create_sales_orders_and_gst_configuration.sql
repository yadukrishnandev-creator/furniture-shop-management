ALTER TABLE customers
    ADD UNIQUE KEY uk_customer_id_branch (id, branch_id);

CREATE TABLE gst_configurations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    gst_code VARCHAR(30) NOT NULL,
    rate DECIMAL(5,2) NOT NULL,
    effective_from DATE NOT NULL,
    effective_to DATE NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    created_by BIGINT NOT NULL,
    updated_by BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_gst_configuration_code_from
        UNIQUE (gst_code, effective_from),
    CONSTRAINT fk_gst_configuration_created_by
        FOREIGN KEY (created_by) REFERENCES users(id),
    CONSTRAINT fk_gst_configuration_updated_by
        FOREIGN KEY (updated_by) REFERENCES users(id),
    CONSTRAINT chk_gst_configuration_rate
        CHECK (rate >= 0 AND rate <= 100),
    CONSTRAINT chk_gst_configuration_dates
        CHECK (effective_to IS NULL OR effective_to > effective_from),
    INDEX idx_gst_configuration_lookup
        (gst_code, active, effective_from, effective_to)
) ENGINE=InnoDB;

CREATE TRIGGER trg_gst_configuration_no_overlap_insert
BEFORE INSERT ON gst_configurations
FOR EACH ROW
BEGIN
    IF NEW.active = TRUE AND EXISTS (
        SELECT 1
        FROM gst_configurations existing
        WHERE existing.gst_code = NEW.gst_code
          AND existing.active = TRUE
          AND existing.effective_from < COALESCE(NEW.effective_to, '9999-12-31')
          AND NEW.effective_from < COALESCE(existing.effective_to, '9999-12-31')
    ) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Active GST configurations cannot overlap';
    END IF;
END;

CREATE TRIGGER trg_gst_configuration_no_overlap_update
BEFORE UPDATE ON gst_configurations
FOR EACH ROW
BEGIN
    IF NEW.active = TRUE AND EXISTS (
        SELECT 1
        FROM gst_configurations existing
        WHERE existing.id <> NEW.id
          AND existing.gst_code = NEW.gst_code
          AND existing.active = TRUE
          AND existing.effective_from < COALESCE(NEW.effective_to, '9999-12-31')
          AND NEW.effective_from < COALESCE(existing.effective_to, '9999-12-31')
    ) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Active GST configurations cannot overlap';
    END IF;
END;

CREATE TABLE sales_orders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    branch_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    currency CHAR(3) NOT NULL DEFAULT 'INR',
    subtotal DECIMAL(14,2) NOT NULL DEFAULT 0,
    discount_total DECIMAL(14,2) NOT NULL DEFAULT 0,
    tax_total DECIMAL(14,2) NOT NULL DEFAULT 0,
    grand_total DECIMAL(14,2) NOT NULL DEFAULT 0,
    notes VARCHAR(1000) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    created_by BIGINT NOT NULL,
    updated_by BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sales_order_id_branch (id, branch_id),
    CONSTRAINT fk_sales_order_branch
        FOREIGN KEY (branch_id) REFERENCES branches(id),
    CONSTRAINT fk_sales_order_customer_branch
        FOREIGN KEY (customer_id, branch_id)
            REFERENCES customers(id, branch_id),
    CONSTRAINT fk_sales_order_created_by
        FOREIGN KEY (created_by) REFERENCES users(id),
    CONSTRAINT fk_sales_order_updated_by
        FOREIGN KEY (updated_by) REFERENCES users(id),
    CONSTRAINT chk_sales_order_status
        CHECK (status IN (
            'DRAFT',
            'CONFIRMED',
            'PARTIALLY_FULFILLED',
            'FULFILLED',
            'CANCELLED'
        )),
    CONSTRAINT chk_sales_order_currency
        CHECK (currency = 'INR'),
    CONSTRAINT chk_sales_order_amounts
        CHECK (
            subtotal >= 0
            AND discount_total >= 0
            AND tax_total >= 0
            AND grand_total >= 0
        ),
    INDEX idx_sales_order_branch_status_created
        (branch_id, status, created_at, id),
    INDEX idx_sales_order_customer_branch_created
        (customer_id, branch_id, created_at, id)
) ENGINE=InnoDB;

CREATE TABLE sales_order_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    sales_order_id BIGINT NOT NULL,
    branch_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_sku_snapshot VARCHAR(64) NOT NULL,
    product_name_snapshot VARCHAR(120) NOT NULL,
    quantity_ordered BIGINT NOT NULL,
    quantity_fulfilled BIGINT NOT NULL DEFAULT 0,
    unit_price DECIMAL(14,2) NOT NULL,
    price_overridden BOOLEAN NOT NULL DEFAULT FALSE,
    discount_type VARCHAR(20) NOT NULL DEFAULT 'NONE',
    discount_value DECIMAL(14,2) NOT NULL DEFAULT 0,
    gross_amount DECIMAL(14,2) NOT NULL,
    discount_amount DECIMAL(14,2) NOT NULL DEFAULT 0,
    gst_configuration_id BIGINT NULL,
    gst_code_snapshot VARCHAR(30) NULL,
    gst_rate DECIMAL(5,2) NOT NULL DEFAULT 0,
    taxable_amount DECIMAL(14,2) NOT NULL,
    tax_amount DECIMAL(14,2) NOT NULL DEFAULT 0,
    line_total DECIMAL(14,2) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sales_order_item_id_order_branch
        (id, sales_order_id, branch_id),
    CONSTRAINT fk_sales_order_item_order_branch
        FOREIGN KEY (sales_order_id, branch_id)
            REFERENCES sales_orders(id, branch_id),
    CONSTRAINT fk_sales_order_item_product
        FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_sales_order_item_gst_configuration
        FOREIGN KEY (gst_configuration_id) REFERENCES gst_configurations(id),
    CONSTRAINT chk_sales_order_item_quantity
        CHECK (
            quantity_ordered > 0
            AND quantity_fulfilled >= 0
            AND quantity_fulfilled <= quantity_ordered
        ),
    CONSTRAINT chk_sales_order_item_unit_price
        CHECK (unit_price >= 0),
    CONSTRAINT chk_sales_order_item_discount
        CHECK (
            discount_value >= 0
            AND discount_amount >= 0
            AND (
                (discount_type = 'NONE' AND discount_value = 0)
                OR (discount_type = 'FIXED')
                OR (discount_type = 'PERCENTAGE' AND discount_value <= 100)
            )
        ),
    CONSTRAINT chk_sales_order_item_discount_type
        CHECK (discount_type IN ('NONE', 'FIXED', 'PERCENTAGE')),
    CONSTRAINT chk_sales_order_item_amounts
        CHECK (
            gross_amount >= 0
            AND discount_amount <= gross_amount
            AND gst_rate >= 0
            AND gst_rate <= 100
            AND taxable_amount >= 0
            AND tax_amount >= 0
            AND line_total >= 0
        ),
    INDEX idx_sales_order_item_order_branch (sales_order_id, branch_id, id),
    INDEX idx_sales_order_item_product (product_id, sales_order_id)
) ENGINE=InnoDB;
