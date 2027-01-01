
CREATE TABLE quotations (
                            id BIGINT NOT NULL AUTO_INCREMENT,
                            branch_id BIGINT NOT NULL,
                            customer_id BIGINT NOT NULL,
                            quotation_number VARCHAR(50) NOT NULL,
                            status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
                            valid_until DATE NULL,
                            currency CHAR(3) NOT NULL DEFAULT 'INR',
                            subtotal DECIMAL(14,2) NOT NULL DEFAULT 0,
                            discount_total DECIMAL(14,2) NOT NULL DEFAULT 0,
                            tax_total DECIMAL(14,2) NOT NULL DEFAULT 0,
                            grand_total DECIMAL(14,2) NOT NULL DEFAULT 0,
                            notes VARCHAR(1000) NULL,
                            converted_sales_order_id BIGINT NULL,
                            created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                            updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
                            created_by BIGINT NOT NULL,
                            updated_by BIGINT NOT NULL,
                            version BIGINT NOT NULL DEFAULT 0,

                            PRIMARY KEY (id),
                            UNIQUE KEY uk_quotation_id_branch (id, branch_id),
                            UNIQUE KEY uk_quotation_number_branch (branch_id, quotation_number),
                            UNIQUE KEY uk_quotation_converted_order (converted_sales_order_id),

                            CONSTRAINT fk_quotation_branch
                                FOREIGN KEY (branch_id) REFERENCES branches(id),

                            CONSTRAINT fk_quotation_customer_branch
                                FOREIGN KEY (customer_id, branch_id)
                                    REFERENCES customers(id, branch_id),

                            CONSTRAINT fk_quotation_created_by
                                FOREIGN KEY (created_by) REFERENCES users(id),

                            CONSTRAINT fk_quotation_updated_by
                                FOREIGN KEY (updated_by) REFERENCES users(id),

                            CONSTRAINT fk_quotation_converted_order
                                FOREIGN KEY (converted_sales_order_id)
                                    REFERENCES sales_orders(id),

                            CONSTRAINT chk_quotation_status
                                CHECK (status IN (
                                                  'DRAFT', 'SENT', 'ACCEPTED', 'REJECTED',
                                                  'EXPIRED', 'CONVERTED', 'CANCELLED'
                                    )),

                            CONSTRAINT chk_quotation_currency
                                CHECK (currency = 'INR'),

                            CONSTRAINT chk_quotation_amounts
                                CHECK (
                                    subtotal >= 0
                                        AND discount_total >= 0
                                        AND tax_total >= 0
                                        AND grand_total >= 0
                                    ),

                            INDEX idx_quotation_branch_status_created
                                (branch_id, status, created_at, id),

                            INDEX idx_quotation_customer_branch
                                (customer_id, branch_id, created_at)
) ENGINE=InnoDB;


CREATE TABLE quotation_items (
                                 id BIGINT NOT NULL AUTO_INCREMENT,
                                 quotation_id BIGINT NOT NULL,
                                 branch_id BIGINT NOT NULL,
                                 product_id BIGINT NOT NULL,

                                 product_sku_snapshot VARCHAR(64) NOT NULL,
                                 product_name_snapshot VARCHAR(120) NOT NULL,

                                 quantity BIGINT NOT NULL,
                                 unit_price DECIMAL(14,2) NOT NULL,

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

                                 UNIQUE KEY uk_quotation_item_id_quotation_branch
                                     (id, quotation_id, branch_id),

                                 CONSTRAINT fk_quotation_item_quotation_branch
                                     FOREIGN KEY (quotation_id, branch_id)
                                         REFERENCES quotations(id, branch_id),

                                 CONSTRAINT fk_quotation_item_product
                                     FOREIGN KEY (product_id) REFERENCES products(id),

                                 CONSTRAINT fk_quotation_item_gst
                                     FOREIGN KEY (gst_configuration_id)
                                         REFERENCES gst_configurations(id),

                                 CONSTRAINT chk_quotation_item_quantity
                                     CHECK (quantity > 0),

                                 CONSTRAINT chk_quotation_item_price
                                     CHECK (unit_price >= 0),

                                 CONSTRAINT chk_quotation_item_discount
                                     CHECK (
                                         discount_value >= 0
                                             AND discount_amount >= 0
                                             AND discount_amount <= gross_amount
                                             AND (
                                             (discount_type = 'NONE' AND discount_value = 0)
                                                 OR discount_type = 'FIXED'
                                                 OR (
                                                 discount_type = 'PERCENTAGE'
                                                     AND discount_value <= 100
                                                 )
                                             )
                                         ),

                                 CONSTRAINT chk_quotation_item_discount_type
                                     CHECK (discount_type IN ('NONE', 'FIXED', 'PERCENTAGE')),

                                 CONSTRAINT chk_quotation_item_amounts
                                     CHECK (
                                         gross_amount >= 0
                                             AND gst_rate >= 0
                                             AND gst_rate <= 100
                                             AND taxable_amount >= 0
                                             AND tax_amount >= 0
                                             AND line_total >= 0
                                         ),

                                 INDEX idx_quotation_item_quotation_branch
                                     (quotation_id, branch_id, id),

                                 INDEX idx_quotation_item_product
                                     (product_id, quotation_id)
) ENGINE=InnoDB;
