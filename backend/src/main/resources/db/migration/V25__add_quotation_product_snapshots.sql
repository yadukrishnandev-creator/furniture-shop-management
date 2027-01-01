ALTER TABLE quotation_items
    ADD COLUMN product_category_snapshot VARCHAR(30) NOT NULL DEFAULT 'OTHER'
    AFTER product_name_snapshot,

    ADD COLUMN product_description_snapshot VARCHAR(1000) NOT NULL DEFAULT ''
        AFTER product_category_snapshot,

    ADD COLUMN product_material_snapshot VARCHAR(255) NULL
        AFTER product_description_snapshot,

    ADD COLUMN product_dimensions_snapshot VARCHAR(255) NULL
        AFTER product_material_snapshot,

    ADD COLUMN product_image_url_snapshot VARCHAR(2048) NULL
        AFTER product_dimensions_snapshot;