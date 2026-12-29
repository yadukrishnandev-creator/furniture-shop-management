CREATE TABLE gst_configuration_active_ranges (
    gst_code VARCHAR(30) NOT NULL,
    effective_from DATE NOT NULL,
    effective_to DATE NULL,
    PRIMARY KEY (gst_code, effective_from),
    CONSTRAINT fk_gst_active_range_code_lock
        FOREIGN KEY (gst_code) REFERENCES gst_configuration_code_locks(gst_code),
    CONSTRAINT chk_gst_active_range_dates
        CHECK (effective_to IS NULL OR effective_to > effective_from),
    INDEX idx_gst_active_range_overlap (gst_code, effective_from, effective_to)
) ENGINE=InnoDB;

INSERT INTO gst_configuration_active_ranges (gst_code, effective_from, effective_to)
SELECT gst_code, effective_from, effective_to
FROM gst_configurations
WHERE active = TRUE;

DROP TRIGGER trg_gst_configuration_no_overlap_insert;
DROP TRIGGER trg_gst_configuration_no_overlap_update;

CREATE TRIGGER trg_gst_configuration_no_overlap_insert
BEFORE INSERT ON gst_configurations
FOR EACH ROW
BEGIN
    DECLARE locked_gst_code VARCHAR(30);
    DECLARE overlapping_effective_from DATE DEFAULT NULL;
    DECLARE CONTINUE HANDLER FOR NOT FOUND
        SET overlapping_effective_from = NULL;

    INSERT IGNORE INTO gst_configuration_code_locks (gst_code)
    VALUES (NEW.gst_code);

    SELECT gst_code
    INTO locked_gst_code
    FROM gst_configuration_code_locks
    WHERE gst_code = NEW.gst_code
    FOR UPDATE;

    IF NEW.active = TRUE THEN
        SELECT effective_from
        INTO overlapping_effective_from
        FROM gst_configuration_active_ranges
        WHERE gst_code = NEW.gst_code
          AND effective_from < COALESCE(NEW.effective_to, '9999-12-31')
          AND NEW.effective_from < COALESCE(effective_to, '9999-12-31')
        LIMIT 1
        FOR UPDATE;

        IF overlapping_effective_from IS NOT NULL THEN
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
    DECLARE overlapping_effective_from DATE DEFAULT NULL;
    DECLARE CONTINUE HANDLER FOR NOT FOUND
        SET overlapping_effective_from = NULL;

    IF NEW.gst_code <> OLD.gst_code THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'GST code cannot be changed after configuration creation';
    END IF;

    SELECT gst_code
    INTO locked_gst_code
    FROM gst_configuration_code_locks
    WHERE gst_code = NEW.gst_code
    FOR UPDATE;

    IF NEW.active = TRUE THEN
        SELECT effective_from
        INTO overlapping_effective_from
        FROM gst_configuration_active_ranges
        WHERE gst_code = NEW.gst_code
          AND effective_from <> OLD.effective_from
          AND effective_from < COALESCE(NEW.effective_to, '9999-12-31')
          AND NEW.effective_from < COALESCE(effective_to, '9999-12-31')
        LIMIT 1
        FOR UPDATE;

        IF overlapping_effective_from IS NOT NULL THEN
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
            (gst_code, effective_from, effective_to)
        VALUES (NEW.gst_code, NEW.effective_from, NEW.effective_to);
    END IF;
END;

CREATE TRIGGER trg_gst_configuration_active_range_update
AFTER UPDATE ON gst_configurations
FOR EACH ROW
BEGIN
    DELETE FROM gst_configuration_active_ranges
    WHERE gst_code = OLD.gst_code
      AND effective_from = OLD.effective_from;

    IF NEW.active = TRUE THEN
        INSERT INTO gst_configuration_active_ranges
            (gst_code, effective_from, effective_to)
        VALUES (NEW.gst_code, NEW.effective_from, NEW.effective_to);
    END IF;
END;

CREATE TRIGGER trg_gst_configuration_active_range_delete
AFTER DELETE ON gst_configurations
FOR EACH ROW
BEGIN
    DELETE FROM gst_configuration_active_ranges
    WHERE gst_code = OLD.gst_code
      AND effective_from = OLD.effective_from;
END;
