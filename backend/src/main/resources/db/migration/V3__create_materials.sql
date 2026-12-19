CREATE TABLE materials (

                           id BIGINT NOT NULL AUTO_INCREMENT,

                           name VARCHAR(120) NOT NULL,

                           brand VARCHAR(100) NOT NULL,

                           specification VARCHAR(255) NOT NULL,

                           unit VARCHAR(30) NOT NULL,

                           price DECIMAL(14,2) NOT NULL,

                           stock DECIMAL(15,3) NOT NULL DEFAULT 0,

                           branch_id BIGINT NOT NULL,

                           created_at DATETIME(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

                           updated_at DATETIME(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

                           created_by BIGINT NOT NULL,

                           updated_by BIGINT NOT NULL,

                           version BIGINT NOT NULL DEFAULT 0,

                           PRIMARY KEY (id),

                           CONSTRAINT fk_material_branch
                               FOREIGN KEY (branch_id)
                                   REFERENCES branches(id),

                           CONSTRAINT fk_material_created_by
                               FOREIGN KEY (created_by)
                                   REFERENCES users(id),

                           CONSTRAINT fk_material_updated_by
                               FOREIGN KEY (updated_by)
                                   REFERENCES users(id),

                           CONSTRAINT uk_material
                               UNIQUE (branch_id, name, brand, specification, unit),

                           CONSTRAINT chk_material_price
                               CHECK (price > 0),

                           CONSTRAINT chk_material_stock
                               CHECK (stock >= 0)
);