-- Dữ liệu demo cho sport_store. Có thể chạy lại sau khi schema hỗ trợ SHOES.
SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO sports (name)
SELECT 'Bóng đá' WHERE NOT EXISTS (SELECT 1 FROM sports WHERE name = 'Bóng đá')
ON DUPLICATE KEY UPDATE id = sports.id;

INSERT INTO brands (name) VALUES ('RAIDLIGHT'), ('COMPRESSPORT'), ('MIZUNO'), ('NIKE')
ON DUPLICATE KEY UPDATE id = brands.id;

CREATE TEMPORARY TABLE demo_products (
    demo_id INT PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    brand VARCHAR(100) NOT NULL,
    sport_id BIGINT NOT NULL,
    category VARCHAR(30) NOT NULL,
    base_price DECIMAL(15,2) NOT NULL,
    description TEXT,
    image_url VARCHAR(500)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO demo_products VALUES
    (1, 'Vest nước chạy trail Responsiv 18L', 'RAIDLIGHT', (SELECT id FROM sports WHERE name = 'Bóng đá'),
     'ACCESSORY', 2189000, 'Vest chạy trail dung tích 18 lít, lưng lưới thoáng khí và ngăn đựng bình nước phía trước.', '/assets/demo-products/trail-vest.webp'),
    (2, 'Áo nam Tri Postural Aero', 'COMPRESSPORT', (SELECT id FROM sports WHERE name = 'Bóng đá'),
     'CLOTHING', 1997000, 'Áo thể thao tay ngắn, vải thoáng và co giãn, phối trắng và xanh chanh.', '/assets/demo-products/tri-shirt.webp'),
    (3, 'Giày đá bóng sân cỏ nhân tạo Mizuno Alpha Pro AS', 'MIZUNO', (SELECT id FROM sports WHERE name = 'Bóng đá'),
     'SHOES', 2550000, 'Giày cổ thấp phối trắng và vàng, đế đinh dăm dành cho sân cỏ nhân tạo.', '/assets/demo-products/turf-gold.webp'),
    (4, 'Giày đá bóng sân cỏ nhân tạo Nike Mercurial Superfly 9 TF', 'NIKE', (SELECT id FROM sports WHERE name = 'Bóng đá'),
     'SHOES', 1699000, 'Giày cổ cao màu xanh mint phối tím, đế cao su đinh dăm cho sân cỏ nhân tạo.',  '/assets/demo-products/turf-mint.webp');

INSERT INTO products (name, brand, sport_id, category, base_price, description, image_url)
SELECT d.name, d.brand, d.sport_id, d.category, d.base_price, d.description, d.image_url
FROM demo_products d
WHERE NOT EXISTS (SELECT 1 FROM products p WHERE p.name = d.name AND p.brand = d.brand);

CREATE TEMPORARY TABLE demo_product_variants (
    demo_id INT NOT NULL,
    sku VARCHAR(50) PRIMARY KEY,
    size_label VARCHAR(30) NOT NULL,
    price_override DECIMAL(15, 2),
    stock INT NOT NULL,
    salespoint_product_id VARCHAR(64)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO demo_product_variants (demo_id, sku, size_label, price_override, stock) VALUES
    (1, 'DEMO-VEST-FREESIZE', 'FreeSize', NULL, 8),
    (2, 'DEMO-TRI-SHIRT-S', 'S', NULL, 4),
    (2, 'DEMO-TRI-SHIRT-L', 'L', NULL, 10),
    (2, 'DEMO-TRI-SHIRT-XL', 'XL', NULL, 6),
    (2, 'DEMO-TRI-SHIRT-XXL', 'XXL', NULL, 0),
    (3, 'DEMO-TURF-GOLD-38', '38', NULL, 5),
    (3, 'DEMO-TURF-GOLD-39', '39', NULL, 6),
    (3, 'DEMO-TURF-GOLD-40', '40', NULL, 8),
    (3, 'DEMO-TURF-GOLD-41', '41', NULL, 9),
    (3, 'DEMO-TURF-GOLD-42', '42', 2490000, 7),
    (3, 'DEMO-TURF-GOLD-43', '43', NULL, 3),
    (3, 'DEMO-TURF-GOLD-44', '44', NULL, 0),
    (4, 'DEMO-TURF-MINT-38', '38', NULL, 0),
    (4, 'DEMO-TURF-MINT-39', '39', NULL, 4),
    (4, 'DEMO-TURF-MINT-40', '40', NULL, 8),
    (4, 'DEMO-TURF-MINT-41', '41', NULL, 10),
    (4, 'DEMO-TURF-MINT-42', '42', NULL, 6),
    (4, 'DEMO-TURF-MINT-43', '43', NULL, 4),
    (4, 'DEMO-TURF-MINT-44', '44', NULL, 3);

UPDATE demo_product_variants d
LEFT JOIN product_variants v ON v.sku = d.sku
LEFT JOIN product existing_product ON existing_product.sku = d.sku
SET d.salespoint_product_id = COALESCE(
    v.salespoint_product_id,
    existing_product.product_id,
    CONCAT('DEMO-', UPPER(MD5(d.sku)))
);

INSERT INTO product (
    dtype, product_id, metric, name, price, brand, product_type, size_label, sku, sport
)
SELECT
    'SportCatalogItem',
    v.salespoint_product_id,
    4,
    p.name,
    CONCAT('VND ', CAST(ROUND(
        CASE WHEN p.seller_id IS NULL THEN p.base_price * 1.02
             ELSE COALESCE(v.price_override, p.base_price)
        END,
        2
    ) AS CHAR)),
    p.brand,
    p.category,
    v.size_label,
    v.sku,
    s.name
FROM demo_product_variants v
JOIN demo_products d ON d.demo_id = v.demo_id
JOIN products p ON p.name = d.name AND p.brand = d.brand
JOIN sports s ON s.id = p.sport_id
ON DUPLICATE KEY UPDATE
    dtype = VALUES(dtype),
    metric = VALUES(metric),
    name = VALUES(name),
    price = VALUES(price),
    brand = VALUES(brand),
    product_type = VALUES(product_type),
    size_label = VALUES(size_label),
    sku = VALUES(sku),
    sport = VALUES(sport);

INSERT INTO product_categories (product_product_id, categories)
SELECT DISTINCT desired.product_product_id, desired.categories
FROM (
    SELECT v.salespoint_product_id AS product_product_id, p.category AS categories
    FROM demo_product_variants v
    JOIN demo_products d ON d.demo_id = v.demo_id
    JOIN products p ON p.name = d.name AND p.brand = d.brand
    UNION ALL
    SELECT v.salespoint_product_id, s.name
    FROM demo_product_variants v
    JOIN demo_products d ON d.demo_id = v.demo_id
    JOIN products p ON p.name = d.name AND p.brand = d.brand
    JOIN sports s ON s.id = p.sport_id
    UNION ALL
    SELECT v.salespoint_product_id, p.brand
    FROM demo_product_variants v
    JOIN demo_products d ON d.demo_id = v.demo_id
    JOIN products p ON p.name = d.name AND p.brand = d.brand
) desired
WHERE desired.categories IS NOT NULL
  AND TRIM(desired.categories) <> ''
  AND NOT EXISTS (
      SELECT 1 FROM product_categories existing_category
      WHERE existing_category.product_product_id = desired.product_product_id
        AND existing_category.categories = desired.categories
  );

UPDATE product_variants existing_variant
JOIN demo_product_variants d ON d.sku = existing_variant.sku
SET existing_variant.salespoint_product_id = d.salespoint_product_id;

INSERT INTO product_variants (product_id, sku, size_label, price_override, salespoint_product_id)
SELECT p.id, v.sku, v.size_label, v.price_override, v.salespoint_product_id
FROM demo_product_variants v
JOIN demo_products d ON d.demo_id = v.demo_id
JOIN products p ON p.name = d.name AND p.brand = d.brand
ON DUPLICATE KEY UPDATE id = product_variants.id;

UPDATE product_variants existing_variant
JOIN demo_product_variants d ON d.sku = existing_variant.sku
SET existing_variant.salespoint_product_id = d.salespoint_product_id;

INSERT INTO inventory (variant_id, quantity)
SELECT variants.id, demo.stock
FROM demo_product_variants demo
JOIN demo_products d ON d.demo_id = demo.demo_id
JOIN products p ON p.name = d.name AND p.brand = d.brand
JOIN product_variants variants ON variants.product_id = p.id AND variants.sku = demo.sku
ON DUPLICATE KEY UPDATE id = inventory.id;

INSERT INTO unique_inventory_item (
    inventory_item_id, quantity_amount, quantity_metric, product_product_id
)
SELECT UUID(), COALESCE(inventory.quantity, demo.stock), 4, demo.salespoint_product_id
FROM demo_product_variants demo
JOIN demo_products source ON source.demo_id = demo.demo_id
JOIN products p ON p.name = source.name AND p.brand = source.brand
JOIN product_variants variants ON variants.product_id = p.id AND variants.sku = demo.sku
JOIN inventory ON inventory.variant_id = variants.id
WHERE NOT EXISTS (
    SELECT 1 FROM unique_inventory_item existing_inventory
    WHERE existing_inventory.product_product_id = demo.salespoint_product_id
);

DROP TEMPORARY TABLE demo_product_variants;
DROP TEMPORARY TABLE demo_products;
COMMIT;
