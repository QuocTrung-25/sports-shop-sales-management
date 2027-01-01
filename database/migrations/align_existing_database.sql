USE sport_store;
SET NAMES utf8mb4;

-- Existing products may legitimately have no image; new product APIs still require one.
ALTER TABLE products
  MODIFY COLUMN image_url VARCHAR(500) NULL;

-- Keep existing sports and brands; add only missing catalog values.
CREATE TABLE IF NOT EXISTS brands (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL UNIQUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO sports (name, description) VALUES
  ('Bóng đá', 'Dụng cụ và trang phục bóng đá'),
  ('Cầu lông', 'Vợt, cầu và phụ kiện cầu lông'),
  ('Chạy bộ', 'Giày và phụ kiện chạy bộ'),
  ('Bóng rổ', 'Dụng cụ bóng rổ'),
  ('Bóng chuyền', 'Dụng cụ và trang phục bóng chuyền'),
  ('Tennis', 'Vợt và phụ kiện tennis'),
  ('Pickleball', 'Vợt và phụ kiện pickleball')
ON DUPLICATE KEY UPDATE id = sports.id;

INSERT INTO brands (name)
SELECT DISTINCT brand
FROM products
WHERE brand IS NOT NULL AND TRIM(brand) <> ''
ON DUPLICATE KEY UPDATE id = brands.id;

INSERT INTO brands (name) VALUES
  ('NIKE'), ('ADIDAS'), ('PUMA'), ('MIZUNO'), ('ZOCKER')
ON DUPLICATE KEY UPDATE id = brands.id;

SET @brand_constraint_sql = IF(
    EXISTS (
        SELECT 1 FROM information_schema.REFERENTIAL_CONSTRAINTS
        WHERE CONSTRAINT_SCHEMA = DATABASE()
          AND TABLE_NAME = 'products' AND CONSTRAINT_NAME = 'fk_product_brand'
    ),
    'DO 0',
    'ALTER TABLE products ADD CONSTRAINT fk_product_brand FOREIGN KEY (brand) REFERENCES brands(name) ON UPDATE CASCADE'
);
PREPARE brand_constraint_statement FROM @brand_constraint_sql;
EXECUTE brand_constraint_statement;
DEALLOCATE PREPARE brand_constraint_statement;
