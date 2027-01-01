USE sport_store;

START TRANSACTION;

UPDATE product p
JOIN product_variants v ON v.salespoint_product_id = p.product_id
SET p.dtype = 'SportCatalogItem'
WHERE p.dtype = 'Product';

UPDATE product
SET metric = 4
WHERE metric IS NULL OR metric <> 4;

UPDATE product
SET price = CONCAT('VND ', TRIM(price))
WHERE price IS NOT NULL
  AND TRIM(price) <> ''
  AND price NOT LIKE 'VND %';

INSERT INTO unique_inventory_item (
  inventory_item_id,
  quantity_amount,
  quantity_metric,
  product_product_id
)
SELECT
  UUID(),
  COALESCE(i.quantity, 0),
  4,
  p.product_id
FROM product_variants v
JOIN product p ON p.product_id = v.salespoint_product_id
LEFT JOIN inventory i ON i.variant_id = v.id
LEFT JOIN unique_inventory_item ui ON ui.product_product_id = p.product_id
WHERE ui.product_product_id IS NULL;

UPDATE inventory i
JOIN product_variants v ON v.id = i.variant_id
JOIN unique_inventory_item ui ON ui.product_product_id = v.salespoint_product_id
SET i.quantity = CAST(ui.quantity_amount AS SIGNED)
WHERE ui.quantity_amount IS NOT NULL
  AND ui.quantity_metric = 4;

DELETE mi
FROM multi_inventory_item mi
JOIN product_variants v ON v.salespoint_product_id = mi.product_product_id;

COMMIT;
