-- Existing pending orders retain the previous stock policy.
SET @checkout_stock_sql = IF(
    EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders'
          AND COLUMN_NAME = 'stock_deducted_at_checkout'
    ),
    'DO 0',
    'ALTER TABLE orders ADD COLUMN stock_deducted_at_checkout BOOLEAN NOT NULL DEFAULT FALSE'
);
PREPARE checkout_stock_statement FROM @checkout_stock_sql;
EXECUTE checkout_stock_statement;
DEALLOCATE PREPARE checkout_stock_statement;
