-- Seller-created products belong to their author; existing products remain admin-managed.
SET @seller_column_sql = IF(
    EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'products' AND COLUMN_NAME = 'seller_id'
    ),
    'SELECT 1',
    'ALTER TABLE products ADD COLUMN seller_id BIGINT NULL'
);
PREPARE seller_column_statement FROM @seller_column_sql;
EXECUTE seller_column_statement;
DEALLOCATE PREPARE seller_column_statement;

SET @seller_index_sql = IF(
    EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'products' AND INDEX_NAME = 'idx_products_seller_active'
    ),
    'SELECT 1',
    'CREATE INDEX idx_products_seller_active ON products (seller_id, is_active)'
);
PREPARE seller_index_statement FROM @seller_index_sql;
EXECUTE seller_index_statement;
DEALLOCATE PREPARE seller_index_statement;

SET @seller_fk_sql = IF(
    EXISTS (
        SELECT 1 FROM information_schema.REFERENTIAL_CONSTRAINTS
        WHERE CONSTRAINT_SCHEMA = DATABASE()
          AND TABLE_NAME = 'products' AND CONSTRAINT_NAME = 'fk_product_seller'
    ),
    'SELECT 1',
    'ALTER TABLE products ADD CONSTRAINT fk_product_seller FOREIGN KEY (seller_id) REFERENCES users(id) ON DELETE SET NULL'
);
PREPARE seller_fk_statement FROM @seller_fk_sql;
EXECUTE seller_fk_statement;
DEALLOCATE PREPARE seller_fk_statement;
