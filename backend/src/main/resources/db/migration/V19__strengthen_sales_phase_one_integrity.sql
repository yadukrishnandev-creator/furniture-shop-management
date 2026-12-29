ALTER TABLE gst_configurations
    ADD UNIQUE KEY uk_gst_configuration_active_reference
        (id, gst_code, effective_from, active);

ALTER TABLE gst_configuration_active_ranges
    ADD COLUMN configuration_id BIGINT NULL AFTER gst_code,
    ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE AFTER effective_to;

UPDATE gst_configuration_active_ranges active_range
JOIN gst_configurations configuration
    ON configuration.gst_code = active_range.gst_code
    AND configuration.effective_from = active_range.effective_from
    AND configuration.active = TRUE
SET active_range.configuration_id = configuration.id;

ALTER TABLE gst_configuration_active_ranges
    MODIFY configuration_id BIGINT NOT NULL,
    ADD UNIQUE KEY uk_gst_active_range_configuration (configuration_id),
    ADD CONSTRAINT chk_gst_active_range_active CHECK (active = TRUE),
    ADD CONSTRAINT fk_gst_active_range_configuration
        FOREIGN KEY (configuration_id, gst_code, effective_from, active)
            REFERENCES gst_configurations(id, gst_code, effective_from, active);

ALTER TABLE sales_invoice_sequences
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE sales_order_items
    ADD COLUMN product_image_url_snapshot VARCHAR(2048) NULL,
    ADD CONSTRAINT chk_sales_order_item_discount_consistency
        CHECK (
            (discount_type = 'NONE' AND discount_value = 0 AND discount_amount = 0)
            OR (discount_type = 'FIXED' AND discount_amount <= discount_value)
            OR (discount_type = 'PERCENTAGE' AND discount_value <= 100)
        ),
    ADD CONSTRAINT chk_sales_order_item_financial_consistency
        CHECK (
            gross_amount = ROUND(unit_price * quantity_ordered, 2)
            AND taxable_amount = gross_amount - discount_amount
            AND tax_amount = ROUND(taxable_amount * gst_rate / 100, 2)
            AND line_total = taxable_amount + tax_amount
        );

ALTER TABLE sales_orders
    ADD CONSTRAINT chk_sales_order_total_consistency
        CHECK (grand_total = subtotal - discount_total + tax_total);

ALTER TABLE sales_invoices
    ADD CONSTRAINT chk_sales_invoice_total_consistency
        CHECK (grand_total = subtotal - discount_total + tax_total);

ALTER TABLE sales_invoice_items
    ADD COLUMN product_image_url_snapshot VARCHAR(2048) NULL,
    ADD CONSTRAINT chk_sales_invoice_item_discount_consistency
        CHECK (
            (discount_type = 'NONE' AND discount_value = 0 AND discount_amount = 0)
            OR (discount_type = 'FIXED' AND discount_amount <= discount_value)
            OR (discount_type = 'PERCENTAGE' AND discount_value <= 100)
        ),
    ADD CONSTRAINT chk_sales_invoice_item_financial_consistency
        CHECK (
            gross_amount = ROUND(unit_price * quantity, 2)
            AND taxable_amount = gross_amount - discount_amount
            AND tax_amount = ROUND(taxable_amount * gst_rate / 100, 2)
            AND line_total = taxable_amount + tax_amount
        );

DROP TRIGGER trg_gst_configuration_no_overlap_insert;
DROP TRIGGER trg_gst_configuration_no_overlap_update;
DROP TRIGGER trg_gst_configuration_active_range_insert;
DROP TRIGGER trg_gst_configuration_active_range_update;
DROP TRIGGER trg_gst_configuration_active_range_delete;

CREATE TRIGGER trg_gst_configuration_no_overlap_insert
BEFORE INSERT ON gst_configurations
FOR EACH ROW
BEGIN
    DECLARE locked_gst_code VARCHAR(30);
    DECLARE overlapping_configuration_id BIGINT DEFAULT NULL;
    DECLARE CONTINUE HANDLER FOR NOT FOUND
        SET overlapping_configuration_id = NULL;

    INSERT IGNORE INTO gst_configuration_code_locks (gst_code)
    VALUES (NEW.gst_code);

    SELECT gst_code
    INTO locked_gst_code
    FROM gst_configuration_code_locks
    WHERE gst_code = NEW.gst_code
    FOR UPDATE;

    IF NEW.active = TRUE THEN
        SELECT configuration_id
        INTO overlapping_configuration_id
        FROM gst_configuration_active_ranges
        WHERE gst_code = NEW.gst_code
          AND effective_from < COALESCE(NEW.effective_to, '9999-12-31')
          AND NEW.effective_from < COALESCE(effective_to, '9999-12-31')
        LIMIT 1
        FOR UPDATE;

        IF overlapping_configuration_id IS NOT NULL THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Active GST configurations cannot overlap';
        END IF;
    END IF;
END;

CREATE TRIGGER trg_gst_configuration_no_overlap_update
BEFORE UPDATE ON gst_configurations
FOR EACH ROW
BEGIN
    DECLARE locked_gst_code VARCHAR(30);
    DECLARE overlapping_configuration_id BIGINT DEFAULT NULL;
    DECLARE CONTINUE HANDLER FOR NOT FOUND
        SET overlapping_configuration_id = NULL;

    IF NEW.gst_code <> OLD.gst_code THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'GST code cannot be changed after configuration creation';
    END IF;

    INSERT IGNORE INTO gst_configuration_code_locks (gst_code)
    VALUES (NEW.gst_code);

    SELECT gst_code
    INTO locked_gst_code
    FROM gst_configuration_code_locks
    WHERE gst_code = NEW.gst_code
    FOR UPDATE;

    DELETE FROM gst_configuration_active_ranges
    WHERE configuration_id = OLD.id;

    IF NEW.active = TRUE THEN
        SELECT configuration_id
        INTO overlapping_configuration_id
        FROM gst_configuration_active_ranges
        WHERE gst_code = NEW.gst_code
          AND effective_from < COALESCE(NEW.effective_to, '9999-12-31')
          AND NEW.effective_from < COALESCE(effective_to, '9999-12-31')
        LIMIT 1
        FOR UPDATE;

        IF overlapping_configuration_id IS NOT NULL THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Active GST configurations cannot overlap';
        END IF;
    END IF;
END;

CREATE TRIGGER trg_gst_configuration_active_range_insert
AFTER INSERT ON gst_configurations
FOR EACH ROW
BEGIN
    IF NEW.active = TRUE THEN
        INSERT INTO gst_configuration_active_ranges
            (gst_code, configuration_id, effective_from, effective_to, active)
        VALUES (
            NEW.gst_code,
            NEW.id,
            NEW.effective_from,
            NEW.effective_to,
            TRUE
        );
    END IF;
END;

CREATE TRIGGER trg_gst_configuration_active_range_update
AFTER UPDATE ON gst_configurations
FOR EACH ROW
BEGIN
    IF NEW.active = TRUE THEN
        INSERT INTO gst_configuration_active_ranges
            (gst_code, configuration_id, effective_from, effective_to, active)
        VALUES (
            NEW.gst_code,
            NEW.id,
            NEW.effective_from,
            NEW.effective_to,
            TRUE
        );
    END IF;
END;

CREATE TRIGGER trg_gst_configuration_active_range_delete
BEFORE DELETE ON gst_configurations
FOR EACH ROW
BEGIN
    DELETE FROM gst_configuration_active_ranges
    WHERE configuration_id = OLD.id;
END;
