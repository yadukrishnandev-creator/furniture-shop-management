DROP TRIGGER trg_gst_configuration_no_overlap_insert;
DROP TRIGGER trg_gst_configuration_no_overlap_update;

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
        SELECT id
        INTO overlapping_configuration_id
        FROM gst_configurations
        WHERE gst_code = NEW.gst_code
          AND active = TRUE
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

    SELECT gst_code
    INTO locked_gst_code
    FROM gst_configuration_code_locks
    WHERE gst_code = NEW.gst_code
    FOR UPDATE;

    IF NEW.active = TRUE THEN
        SELECT id
        INTO overlapping_configuration_id
        FROM gst_configurations
        WHERE id <> NEW.id
          AND gst_code = NEW.gst_code
          AND active = TRUE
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
