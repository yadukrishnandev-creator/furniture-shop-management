CREATE TABLE suppliers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(120) NOT NULL,
    contact_person VARCHAR(120) NOT NULL,
    phone VARCHAR(15) NOT NULL,
    email VARCHAR(150),
    address VARCHAR(500) NOT NULL,
    branch_id BIGINT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    created_by BIGINT NOT NULL,
    updated_by BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_supplier_branch
        FOREIGN KEY (branch_id) REFERENCES branches(id),
    CONSTRAINT fk_supplier_created_by
        FOREIGN KEY (created_by) REFERENCES users(id),
    CONSTRAINT fk_supplier_updated_by
        FOREIGN KEY (updated_by) REFERENCES users(id),
    INDEX idx_supplier_branch_active (branch_id, active)
);
