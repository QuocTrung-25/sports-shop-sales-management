SET @base_price_snapshot_sql = IF(
    EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'order_items'
          AND COLUMN_NAME = 'base_price_snapshot'
    ),
    'SELECT 1',
    'ALTER TABLE order_items ADD COLUMN base_price_snapshot DECIMAL(15,2) NULL'
);
PREPARE base_price_snapshot_statement FROM @base_price_snapshot_sql;
EXECUTE base_price_snapshot_statement;
DEALLOCATE PREPARE base_price_snapshot_statement;
