CREATE TABLE IF NOT EXISTS brands (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Keep the names already used by products and the standard filter choices.
INSERT INTO brands (name)
SELECT DISTINCT brand FROM products
ON DUPLICATE KEY UPDATE id = brands.id;

INSERT INTO brands (name) VALUES ('NIKE'), ('ADIDAS'), ('PUMA'), ('MIZUNO'), ('ZOCKER')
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
