ALTER TABLE sales_order_items
    ADD COLUMN product_category_snapshot VARCHAR(30) NOT NULL,
    ADD COLUMN product_description_snapshot VARCHAR(1000) NOT NULL,
    ADD COLUMN product_material_snapshot VARCHAR(255) NULL,
    ADD COLUMN product_dimensions_snapshot VARCHAR(255) NULL;

ALTER TABLE sales_invoice_items
    ADD COLUMN product_category_snapshot VARCHAR(30) NOT NULL,
    ADD COLUMN product_description_snapshot VARCHAR(1000) NOT NULL,
    ADD COLUMN product_material_snapshot VARCHAR(255) NULL,
    ADD COLUMN product_dimensions_snapshot VARCHAR(255) NULL;
