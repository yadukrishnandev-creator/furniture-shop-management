CREATE TABLE gst_configuration_code_locks (
    gst_code VARCHAR(30) NOT NULL,
    PRIMARY KEY (gst_code)
) ENGINE=InnoDB;

INSERT INTO gst_configuration_code_locks (gst_code)
SELECT DISTINCT gst_code
FROM gst_configurations;

ALTER TABLE gst_configurations
    ADD CONSTRAINT fk_gst_configuration_code_lock
        FOREIGN KEY (gst_code) REFERENCES gst_configuration_code_locks(gst_code);

DROP TRIGGER trg_gst_configuration_no_overlap_insert;
DROP TRIGGER trg_gst_configuration_no_overlap_update;

CREATE TRIGGER trg_gst_configuration_no_overlap_insert
BEFORE INSERT ON gst_configurations
FOR EACH ROW
BEGIN
    DECLARE locked_gst_code VARCHAR(30);

    INSERT IGNORE INTO gst_configuration_code_locks (gst_code)
    VALUES (NEW.gst_code);

    SELECT gst_code
    INTO locked_gst_code
    FROM gst_configuration_code_locks
    WHERE gst_code = NEW.gst_code
    FOR UPDATE;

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
    DECLARE locked_gst_code VARCHAR(30);

    IF NEW.gst_code <> OLD.gst_code THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'GST code cannot be changed after configuration creation';
    END IF;

    SELECT gst_code
    INTO locked_gst_code
    FROM gst_configuration_code_locks
    WHERE gst_code = NEW.gst_code
    FOR UPDATE;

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
