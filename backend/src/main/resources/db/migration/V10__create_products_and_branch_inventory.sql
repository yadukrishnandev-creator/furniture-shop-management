CREATE TABLE products (
    id BIGINT NOT NULL AUTO_INCREMENT,
    sku VARCHAR(64) NOT NULL,
    name VARCHAR(120) NOT NULL,
    category VARCHAR(30) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    cost_price DECIMAL(14,2) NOT NULL,
    selling_price DECIMAL(14,2) NOT NULL,
    image_url VARCHAR(2048) NULL,
    material VARCHAR(255) NULL,
    dimensions VARCHAR(255) NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    created_by BIGINT NOT NULL,
    updated_by BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_product_sku UNIQUE (sku),
    CONSTRAINT fk_product_created_by
        FOREIGN KEY (created_by) REFERENCES users(id),
    CONSTRAINT fk_product_updated_by
        FOREIGN KEY (updated_by) REFERENCES users(id),
    CONSTRAINT chk_product_category
        CHECK (category IN (
            'LIVING_ROOM',
            'BEDROOM',
            'DINING',
            'OFFICE',
            'OUTDOOR',
            'STORAGE',
            'DECOR'
        )),
    CONSTRAINT chk_product_cost_price
        CHECK (cost_price >= 0),
    CONSTRAINT chk_product_selling_price
        CHECK (selling_price > 0),
    INDEX idx_product_active_name (active, name, id)
) ENGINE=InnoDB;

CREATE TABLE product_branch_inventory (
    branch_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity BIGINT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (branch_id, product_id),
    CONSTRAINT fk_product_branch_inventory_branch
        FOREIGN KEY (branch_id) REFERENCES branches(id),
    CONSTRAINT fk_product_branch_inventory_product
        FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT chk_product_branch_inventory_quantity
        CHECK (quantity >= 0),
    INDEX idx_product_branch_inventory_product (product_id, branch_id)
) ENGINE=InnoDB;
