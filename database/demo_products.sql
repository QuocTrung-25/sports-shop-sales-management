-- Dữ liệu demo cho sport_store. Có thể chạy lại sau khi schema hỗ trợ SHOES.
SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO sports (name)
SELECT 'Bóng đá' WHERE NOT EXISTS (SELECT 1 FROM sports WHERE name = 'Bóng đá')
ON DUPLICATE KEY UPDATE id = sports.id;

INSERT INTO brands (name) VALUES ('RAIDLIGHT'), ('COMPRESSPORT'), ('MIZUNO'), ('NIKE')
ON DUPLICATE KEY UPDATE id = brands.id;

INSERT INTO products (id, name, brand, sport_id, category, base_price, description, image_url) VALUES
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810001', 'Vest nước chạy trail Responsiv 18L', 'RAIDLIGHT', (SELECT id FROM sports WHERE name = 'Bóng đá'),
     'ACCESSORY', 2189000, 'Vest chạy trail dung tích 18 lít, lưng lưới thoáng khí và ngăn đựng bình nước phía trước.', '/assets/demo-products/trail-vest.webp'),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810002', 'Áo nam Tri Postural Aero', 'COMPRESSPORT', (SELECT id FROM sports WHERE name = 'Bóng đá'),
     'CLOTHING', 1997000, 'Áo thể thao tay ngắn, vải thoáng và co giãn, phối trắng và xanh chanh.', '/assets/demo-products/tri-shirt.webp'),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810003', 'Giày đá bóng sân cỏ nhân tạo Mizuno Alpha Pro AS', 'MIZUNO', (SELECT id FROM sports WHERE name = 'Bóng đá'),
     'SHOES', 2550000, 'Giày cổ thấp phối trắng và vàng, đế đinh dăm dành cho sân cỏ nhân tạo.', '/assets/demo-products/turf-gold.webp'),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810004', 'Giày đá bóng sân cỏ nhân tạo Nike Mercurial Superfly 9 TF', 'NIKE', (SELECT id FROM sports WHERE name = 'Bóng đá'),
     'SHOES', 1699000, 'Giày cổ cao màu xanh mint phối tím, đế cao su đinh dăm cho sân cỏ nhân tạo.', '/assets/demo-products/turf-mint.webp')
ON DUPLICATE KEY UPDATE id = products.id;

CREATE TEMPORARY TABLE demo_product_variants (
    product_id VARCHAR(36) NOT NULL,
    sku VARCHAR(50) PRIMARY KEY,
    size_label VARCHAR(30) NOT NULL,
    price_override DECIMAL(15, 2),
    stock INT NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO demo_product_variants (product_id, sku, size_label, price_override, stock) VALUES
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810001', 'DEMO-VEST-FREESIZE', 'FreeSize', NULL, 8),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810002', 'DEMO-TRI-SHIRT-S', 'S', NULL, 4),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810002', 'DEMO-TRI-SHIRT-L', 'L', NULL, 10),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810002', 'DEMO-TRI-SHIRT-XL', 'XL', NULL, 6),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810002', 'DEMO-TRI-SHIRT-XXL', 'XXL', NULL, 0),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810003', 'DEMO-TURF-GOLD-38', '38', NULL, 5),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810003', 'DEMO-TURF-GOLD-39', '39', NULL, 6),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810003', 'DEMO-TURF-GOLD-40', '40', NULL, 8),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810003', 'DEMO-TURF-GOLD-41', '41', NULL, 9),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810003', 'DEMO-TURF-GOLD-42', '42', 2490000, 7),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810003', 'DEMO-TURF-GOLD-43', '43', NULL, 3),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810003', 'DEMO-TURF-GOLD-44', '44', NULL, 0),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810004', 'DEMO-TURF-MINT-38', '38', NULL, 0),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810004', 'DEMO-TURF-MINT-39', '39', NULL, 4),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810004', 'DEMO-TURF-MINT-40', '40', NULL, 8),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810004', 'DEMO-TURF-MINT-41', '41', NULL, 10),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810004', 'DEMO-TURF-MINT-42', '42', NULL, 6),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810004', 'DEMO-TURF-MINT-43', '43', NULL, 4),
    ('07c9b1b8-7c62-4eb5-a2e8-9f00b0810004', 'DEMO-TURF-MINT-44', '44', NULL, 3);

INSERT INTO product_variants (id, product_id, sku, size_label, price_override)
SELECT UUID(), product_id, sku, size_label, price_override
FROM demo_product_variants
ON DUPLICATE KEY UPDATE id = product_variants.id;

INSERT INTO inventory (id, variant_id, quantity)
SELECT UUID(), variants.id, demo.stock
FROM demo_product_variants demo
JOIN product_variants variants ON variants.product_id = demo.product_id AND variants.sku = demo.sku
ON DUPLICATE KEY UPDATE id = inventory.id;

DROP TEMPORARY TABLE demo_product_variants;
COMMIT;
