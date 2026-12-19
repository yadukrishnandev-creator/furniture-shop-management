CREATE TABLE customers (

                           id BIGINT NOT NULL AUTO_INCREMENT,

                           name VARCHAR(120) NOT NULL,

                           phone VARCHAR(15) NOT NULL,

                           email VARCHAR(150),

                           address VARCHAR(500) NOT NULL,

                           branch_id BIGINT NOT NULL,

                           active BOOLEAN NOT NULL DEFAULT TRUE,

                           created_at DATETIME(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

                           updated_at DATETIME(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

                           created_by BIGINT NOT NULL,

                           updated_by BIGINT NOT NULL,

                           version BIGINT NOT NULL DEFAULT 0,

                           PRIMARY KEY (id),

                           CONSTRAINT fk_customer_branch
                               FOREIGN KEY (branch_id)
                                   REFERENCES branches(id),

                           CONSTRAINT fk_customer_created_by
                               FOREIGN KEY (created_by)
                                   REFERENCES users(id),

                           CONSTRAINT fk_customer_updated_by
                               FOREIGN KEY (updated_by)
                                   REFERENCES users(id),

                           CONSTRAINT uk_customer_branch_phone
                               UNIQUE (branch_id, phone)
);