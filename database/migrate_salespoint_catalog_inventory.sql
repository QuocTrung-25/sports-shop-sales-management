-- Run against the existing sport_store database after its current schema/data is loaded.
-- Backfills all application variants into Salespoint Catalog and UniqueInventory.
-- It never modifies multi_inventory_item; unique_inventory_item remains canonical.
USE sport_store;

DROP PROCEDURE IF EXISTS migrate_salespoint_catalog_inventory;
DELIMITER $$
CREATE PROCEDURE migrate_salespoint_catalog_inventory()
BEGIN
    DECLARE variant_count INT DEFAULT 0;
    DECLARE unmapped_variants INT DEFAULT 0;
    DECLARE products_without_variants INT DEFAULT 0;
    DECLARE invalid_inventory_items INT DEFAULT 0;

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    SELECT COUNT(*) INTO variant_count FROM product_variants;
    IF variant_count = 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'No product variants found; no migration changes were applied.';
    END IF;

    SELECT COUNT(*) INTO products_without_variants
    FROM products p
    WHERE NOT EXISTS (
        SELECT 1 FROM product_variants v WHERE v.product_id = p.id
    );

    IF products_without_variants > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Found products without variants; each product needs a Salespoint Catalog item before migration.';
    END IF;

    START TRANSACTION;

    -- Repair the Salespoint representation of every existing SKU.
    UPDATE product sp
    JOIN product_variants v ON v.sku = sp.sku
    JOIN products p ON p.id = v.product_id
    JOIN sports s ON s.id = p.sport_id
    SET sp.dtype = 'SportCatalogItem',
        sp.metric = 4,
        sp.name = p.name,
        sp.price = CONCAT(
            'VND ',
            CAST(ROUND(
                CASE WHEN p.seller_id IS NULL THEN p.base_price * 1.02
                     ELSE COALESCE(v.price_override, p.base_price)
                END,
                2
            ) AS CHAR)
        ),
        sp.brand = p.brand,
        sp.product_type = p.category,
        sp.size_label = v.size_label,
        sp.sku = v.sku,
        sp.sport = s.name
    WHERE sp.sku = v.sku;

    -- Create a Salespoint Catalog item for variants whose legacy dump had no item.
    INSERT INTO product (
        dtype, product_id, metric, name, price, brand, product_type, size_label, sku, sport
    )
    SELECT
        'SportCatalogItem',
        UUID(),
        4,
        p.name,
        CONCAT(
            'VND ',
            CAST(ROUND(
                CASE WHEN p.seller_id IS NULL THEN p.base_price * 1.02
                     ELSE COALESCE(v.price_override, p.base_price)
                END,
                2
            ) AS CHAR)
        ),
        p.brand,
        p.category,
        v.size_label,
        v.sku,
        s.name
    FROM product_variants v
    JOIN products p ON p.id = v.product_id
    JOIN sports s ON s.id = p.sport_id
    WHERE NOT EXISTS (
        SELECT 1 FROM product sp WHERE sp.sku = v.sku
    );

    -- Link every variant to the matching Salespoint Catalog item.
    UPDATE product_variants v
    JOIN product sp ON sp.sku = v.sku
    SET v.salespoint_product_id = sp.product_id
    WHERE sp.dtype = 'SportCatalogItem';

    -- Rebuild category metadata for every mapped variant.
    INSERT INTO product_categories (product_product_id, categories)
    SELECT DISTINCT desired.product_product_id, desired.categories
    FROM (
        SELECT v.salespoint_product_id AS product_product_id, p.category AS categories
        FROM product_variants v
        JOIN products p ON p.id = v.product_id
        WHERE v.salespoint_product_id IS NOT NULL
        UNION ALL
        SELECT v.salespoint_product_id, s.name
        FROM product_variants v
        JOIN products p ON p.id = v.product_id
        JOIN sports s ON s.id = p.sport_id
        WHERE v.salespoint_product_id IS NOT NULL
        UNION ALL
        SELECT v.salespoint_product_id, p.brand
        FROM product_variants v
        JOIN products p ON p.id = v.product_id
        WHERE v.salespoint_product_id IS NOT NULL
    ) desired
    WHERE desired.categories IS NOT NULL
      AND TRIM(desired.categories) <> ''
      AND NOT EXISTS (
          SELECT 1
          FROM product_categories existing_category
          WHERE existing_category.product_product_id = desired.product_product_id
            AND existing_category.categories = desired.categories
      );

    -- Preserve existing UniqueInventory stock, or seed from inventory mirror for legacy rows.
    INSERT INTO unique_inventory_item (
        inventory_item_id, quantity_amount, quantity_metric, product_product_id
    )
    SELECT
        UUID(),
        COALESCE(existing_inventory.quantity_amount, COALESCE(mirror.quantity, 0)),
        4,
        v.salespoint_product_id
    FROM product_variants v
    LEFT JOIN inventory mirror ON mirror.variant_id = v.id
    LEFT JOIN unique_inventory_item existing_inventory
        ON existing_inventory.product_product_id = v.salespoint_product_id
    WHERE v.salespoint_product_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1
          FROM unique_inventory_item i
          WHERE i.product_product_id = v.salespoint_product_id
      );

    SELECT COUNT(*) INTO invalid_inventory_items
    FROM product_variants v
    LEFT JOIN product p ON p.product_id = v.salespoint_product_id
    LEFT JOIN unique_inventory_item i ON i.product_product_id = p.product_id
    WHERE v.salespoint_product_id IS NULL
       OR TRIM(v.salespoint_product_id) = ''
       OR p.product_id IS NULL
       OR p.dtype IS NULL
       OR p.dtype <> 'SportCatalogItem'
       OR p.sku IS NULL
       OR p.sku <> v.sku
       OR i.inventory_item_id IS NULL
       OR i.quantity_amount IS NULL
       OR i.quantity_metric IS NULL
       OR i.quantity_metric <> 4
       OR i.quantity_amount < 0
       OR i.quantity_amount > 2147483647
       OR i.quantity_amount <> ROUND(i.quantity_amount, 0);

    IF invalid_inventory_items > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Catalog/UniqueInventory still contains invalid rows; migration changes were rolled back.';
    END IF;

    -- Keep inventory as a mirror and preserve its minimum-stock threshold.
    INSERT INTO inventory (variant_id, quantity, min_stock_threshold)
    SELECT v.id, CAST(i.quantity_amount AS SIGNED), 5
    FROM product_variants v
    JOIN unique_inventory_item i ON i.product_product_id = v.salespoint_product_id
    LEFT JOIN inventory mirror ON mirror.variant_id = v.id
    WHERE mirror.id IS NULL;

    UPDATE inventory mirror
    JOIN product_variants v ON v.id = mirror.variant_id
    JOIN unique_inventory_item i ON i.product_product_id = v.salespoint_product_id
    SET mirror.quantity = CAST(i.quantity_amount AS SIGNED);

    SELECT COUNT(*) INTO unmapped_variants
    FROM product_variants
    WHERE salespoint_product_id IS NULL OR TRIM(salespoint_product_id) = '';

    IF unmapped_variants > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Unmapped variants remain after backfill; migration changes were rolled back.';
    END IF;

    COMMIT;
END$$
DELIMITER ;

CALL migrate_salespoint_catalog_inventory();
DROP PROCEDURE IF EXISTS migrate_salespoint_catalog_inventory;

ALTER TABLE product_variants
    MODIFY salespoint_product_id VARCHAR(64) NOT NULL;

DROP TABLE IF EXISTS sport_products;

SELECT
    v.id AS variant_id,
    v.sku,
    v.salespoint_product_id,
    i.quantity_amount AS salespoint_stock,
    i.quantity_metric
FROM product_variants v
JOIN unique_inventory_item i ON i.product_product_id = v.salespoint_product_id
ORDER BY v.id;
