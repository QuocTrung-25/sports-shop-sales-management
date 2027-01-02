USE sport_store;
START TRANSACTION;

-- Danh sach anh mau neutral ve the thao.
-- Chi cap nhat cac san pham da ton tai; khong INSERT san pham moi.

UPDATE products SET image_url='/assets/products/sport-001.svg' WHERE id=1;
UPDATE products SET image_url='/assets/products/sport-002.svg' WHERE id=2;
UPDATE products SET image_url='/assets/products/sport-003.svg' WHERE id=3;
UPDATE products SET image_url='/assets/products/sport-004.svg' WHERE id=4;
UPDATE products SET image_url='/assets/products/sport-005.svg' WHERE id=5;
UPDATE products SET image_url='/assets/products/sport-006.svg' WHERE id=6;
UPDATE products SET image_url='/assets/products/sport-007.svg' WHERE id=7;
UPDATE products SET image_url='/assets/products/sport-008.svg' WHERE id=8;
UPDATE products SET image_url='/assets/products/sport-009.svg' WHERE id=9;
UPDATE products SET image_url='/assets/products/sport-010.svg' WHERE id=10;
UPDATE products SET image_url='/assets/products/sport-011.svg' WHERE id=11;
UPDATE products SET image_url='/assets/products/sport-012.svg' WHERE id=12;
UPDATE products SET image_url='/assets/products/sport-013.svg' WHERE id=13;
UPDATE products SET image_url='/assets/products/sport-014.svg' WHERE id=14;
UPDATE products SET image_url='/assets/products/sport-015.svg' WHERE id=15;
UPDATE products SET image_url='/assets/products/sport-016.svg' WHERE id=16;
UPDATE products SET image_url='/assets/products/sport-017.svg' WHERE id=17;
UPDATE products SET image_url='/assets/products/sport-018.svg' WHERE id=18;
UPDATE products SET image_url='/assets/products/sport-019.svg' WHERE id=19;
UPDATE products SET image_url='/assets/products/sport-020.svg' WHERE id=20;
UPDATE products SET image_url='/assets/products/sport-021.svg' WHERE id=21;
UPDATE products SET image_url='/assets/products/sport-022.svg' WHERE id=22;

-- Kiem tra san pham co con dung duong anh cu hoac chua co anh.
SELECT id, name, image_url FROM products WHERE image_url IS NULL OR image_url NOT LIKE '/assets/products/sport-%';

COMMIT;