DROP TRIGGER trg_gst_configuration_code_lock_no_update;

CREATE TRIGGER trg_gst_configuration_code_lock_no_update
BEFORE UPDATE ON gst_configuration_code_locks
FOR EACH ROW
BEGIN
    IF NEW.gst_code <> OLD.gst_code THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'GST code lock keys are immutable';
    END IF;
END;

DROP PROCEDURE sp_gst_configuration_create;
DROP PROCEDURE sp_gst_configuration_update;
DROP PROCEDURE sp_gst_configuration_set_active;
DROP PROCEDURE sp_gst_configuration_delete;

CREATE PROCEDURE sp_gst_configuration_create(
    IN p_gst_code VARCHAR(30),
    IN p_rate DECIMAL(5,2),
    IN p_effective_from DATE,
    IN p_effective_to DATE,
    IN p_active BOOLEAN,
    IN p_user_id BIGINT
)
SQL SECURITY DEFINER
BEGIN
    DECLARE v_locked_gst_code VARCHAR(30);
    DECLARE v_overlapping_id BIGINT DEFAULT NULL;
    DECLARE v_not_found BOOLEAN DEFAULT FALSE;
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_not_found = TRUE;

    IF p_gst_code IS NULL OR CHAR_LENGTH(TRIM(p_gst_code)) = 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'GST code is required';
    END IF;

    INSERT INTO gst_configuration_code_locks (gst_code)
    VALUES (p_gst_code)
    ON DUPLICATE KEY UPDATE gst_code = p_gst_code;

    SELECT gst_code
    INTO v_locked_gst_code
    FROM gst_configuration_code_locks
    WHERE gst_code = p_gst_code
    FOR UPDATE;

    IF p_active = TRUE THEN
        SELECT id
        INTO v_overlapping_id
        FROM gst_configurations
        WHERE gst_code = p_gst_code
          AND active = TRUE
          AND effective_from < COALESCE(p_effective_to, '9999-12-31')
          AND p_effective_from < COALESCE(effective_to, '9999-12-31')
        LIMIT 1
        FOR UPDATE;

        IF v_not_found = FALSE AND v_overlapping_id IS NOT NULL THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Active GST configurations cannot overlap';
        END IF;
    END IF;

    INSERT INTO gst_configurations
        (gst_code, rate, effective_from, effective_to, active, created_by, updated_by)
    VALUES
        (p_gst_code, p_rate, p_effective_from, p_effective_to, p_active, p_user_id, p_user_id);
END;

CREATE PROCEDURE sp_gst_configuration_update(
    IN p_configuration_id BIGINT,
    IN p_gst_code VARCHAR(30),
    IN p_rate DECIMAL(5,2),
    IN p_effective_from DATE,
    IN p_effective_to DATE,
    IN p_updated_by BIGINT
)
SQL SECURITY DEFINER
BEGIN
    DECLARE v_locked_gst_code VARCHAR(30);
    DECLARE v_target_active BOOLEAN DEFAULT NULL;
    DECLARE v_overlapping_id BIGINT DEFAULT NULL;
    DECLARE v_not_found BOOLEAN DEFAULT FALSE;
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_not_found = TRUE;

    INSERT INTO gst_configuration_code_locks (gst_code)
    VALUES (p_gst_code)
    ON DUPLICATE KEY UPDATE gst_code = p_gst_code;

    SELECT gst_code
    INTO v_locked_gst_code
    FROM gst_configuration_code_locks
    WHERE gst_code = p_gst_code
    FOR UPDATE;

    SELECT active
    INTO v_target_active
    FROM gst_configurations
    WHERE id = p_configuration_id
      AND gst_code = p_gst_code
    FOR UPDATE;

    IF v_not_found = TRUE THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'GST configuration was not found for the supplied code';
    END IF;

    IF v_target_active = TRUE THEN
        SET v_not_found = FALSE;
        SELECT id
        INTO v_overlapping_id
        FROM gst_configurations
        WHERE id <> p_configuration_id
          AND gst_code = p_gst_code
          AND active = TRUE
          AND effective_from < COALESCE(p_effective_to, '9999-12-31')
          AND p_effective_from < COALESCE(effective_to, '9999-12-31')
        LIMIT 1
        FOR UPDATE;

        IF v_not_found = FALSE AND v_overlapping_id IS NOT NULL THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Active GST configurations cannot overlap';
        END IF;
    END IF;

    UPDATE gst_configurations
    SET rate = p_rate,
        effective_from = p_effective_from,
        effective_to = p_effective_to,
        updated_by = p_updated_by,
        version = version + 1
    WHERE id = p_configuration_id
      AND gst_code = p_gst_code;
END;

CREATE PROCEDURE sp_gst_configuration_set_active(
    IN p_configuration_id BIGINT,
    IN p_gst_code VARCHAR(30),
    IN p_active BOOLEAN,
    IN p_updated_by BIGINT
)
SQL SECURITY DEFINER
BEGIN
    DECLARE v_locked_gst_code VARCHAR(30);
    DECLARE v_target_active BOOLEAN DEFAULT NULL;
    DECLARE v_effective_from DATE;
    DECLARE v_effective_to DATE;
    DECLARE v_overlapping_id BIGINT DEFAULT NULL;
    DECLARE v_not_found BOOLEAN DEFAULT FALSE;
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_not_found = TRUE;

    INSERT INTO gst_configuration_code_locks (gst_code)
    VALUES (p_gst_code)
    ON DUPLICATE KEY UPDATE gst_code = p_gst_code;

    SELECT gst_code
    INTO v_locked_gst_code
    FROM gst_configuration_code_locks
    WHERE gst_code = p_gst_code
    FOR UPDATE;

    SELECT active, effective_from, effective_to
    INTO v_target_active, v_effective_from, v_effective_to
    FROM gst_configurations
    WHERE id = p_configuration_id
      AND gst_code = p_gst_code
    FOR UPDATE;

    IF v_not_found = TRUE THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'GST configuration was not found for the supplied code';
    END IF;

    IF p_active = TRUE THEN
        SET v_not_found = FALSE;
        SELECT id
        INTO v_overlapping_id
        FROM gst_configurations
        WHERE id <> p_configuration_id
          AND gst_code = p_gst_code
          AND active = TRUE
          AND effective_from < COALESCE(v_effective_to, '9999-12-31')
          AND v_effective_from < COALESCE(effective_to, '9999-12-31')
        LIMIT 1
        FOR UPDATE;

        IF v_not_found = FALSE AND v_overlapping_id IS NOT NULL THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Active GST configurations cannot overlap';
        END IF;
    END IF;

    UPDATE gst_configurations
    SET active = p_active,
        updated_by = p_updated_by,
        version = version + 1
    WHERE id = p_configuration_id
      AND gst_code = p_gst_code;
END;

CREATE PROCEDURE sp_gst_configuration_delete(
    IN p_configuration_id BIGINT,
    IN p_gst_code VARCHAR(30)
)
SQL SECURITY DEFINER
BEGIN
    DECLARE v_locked_gst_code VARCHAR(30);
    DECLARE v_target_id BIGINT DEFAULT NULL;
    DECLARE v_not_found BOOLEAN DEFAULT FALSE;
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_not_found = TRUE;

    INSERT INTO gst_configuration_code_locks (gst_code)
    VALUES (p_gst_code)
    ON DUPLICATE KEY UPDATE gst_code = p_gst_code;

    SELECT gst_code
    INTO v_locked_gst_code
    FROM gst_configuration_code_locks
    WHERE gst_code = p_gst_code
    FOR UPDATE;

    SELECT id
    INTO v_target_id
    FROM gst_configurations
    WHERE id = p_configuration_id
      AND gst_code = p_gst_code
    FOR UPDATE;

    IF v_not_found = TRUE THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'GST configuration was not found for the supplied code';
    END IF;

    DELETE FROM gst_configurations
    WHERE id = p_configuration_id
      AND gst_code = p_gst_code;
END;
