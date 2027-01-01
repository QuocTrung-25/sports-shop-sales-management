USE sport_store;

CREATE TABLE IF NOT EXISTS suppliers (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(200) NOT NULL UNIQUE,
  phone VARCHAR(30) NULL,
  email VARCHAR(150) NULL,
  address VARCHAR(500) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS supplier_products (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  supplier_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_supplier_product_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers(id) ON DELETE CASCADE,
  CONSTRAINT fk_supplier_product_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
  UNIQUE KEY uk_supplier_product (supplier_id, product_id),
  INDEX idx_supplier_products_product (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET @add_supplier_id_sql = IF(
  EXISTS (
    SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'inventory_imports'
      AND COLUMN_NAME = 'supplier_id'
  ),
  'SELECT 1',
  'ALTER TABLE inventory_imports ADD COLUMN supplier_id BIGINT NULL'
);
PREPARE add_supplier_id_statement FROM @add_supplier_id_sql;
EXECUTE add_supplier_id_statement;
DEALLOCATE PREPARE add_supplier_id_statement;

SET @add_import_supplier_index_sql = IF(
  EXISTS (
    SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'inventory_imports'
      AND INDEX_NAME = 'idx_inventory_import_supplier'
  ),
  'SELECT 1',
  'CREATE INDEX idx_inventory_import_supplier ON inventory_imports (supplier_id)'
);
PREPARE add_import_supplier_index_statement FROM @add_import_supplier_index_sql;
EXECUTE add_import_supplier_index_statement;
DEALLOCATE PREPARE add_import_supplier_index_statement;

SET @add_import_supplier_fk_sql = IF(
  EXISTS (
    SELECT 1 FROM information_schema.TABLE_CONSTRAINTS
    WHERE CONSTRAINT_SCHEMA = DATABASE()
      AND TABLE_NAME = 'inventory_imports'
      AND CONSTRAINT_NAME = 'fk_import_supplier'
      AND CONSTRAINT_TYPE = 'FOREIGN KEY'
  ),
  'SELECT 1',
  'ALTER TABLE inventory_imports ADD CONSTRAINT fk_import_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers(id) ON DELETE SET NULL'
);
PREPARE add_import_supplier_fk_statement FROM @add_import_supplier_fk_sql;
EXECUTE add_import_supplier_fk_statement;
DEALLOCATE PREPARE add_import_supplier_fk_statement;

INSERT INTO suppliers (name)
SELECT DISTINCT TRIM(supplier_name)
FROM inventory_imports
WHERE supplier_name IS NOT NULL AND TRIM(supplier_name) <> ''
ON DUPLICATE KEY UPDATE name = VALUES(name);

UPDATE inventory_imports i
JOIN suppliers s ON s.name = TRIM(i.supplier_name)
SET i.supplier_id = s.id
WHERE i.supplier_id IS NULL;

INSERT INTO supplier_products (supplier_id, product_id)
SELECT DISTINCT i.supplier_id, v.product_id
FROM inventory_imports i
JOIN inventory_import_items ii ON ii.import_id = i.id
JOIN product_variants v ON v.id = ii.variant_id
WHERE i.supplier_id IS NOT NULL
ON DUPLICATE KEY UPDATE product_id = VALUES(product_id);
