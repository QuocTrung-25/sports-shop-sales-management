-- Existing products remain available both online and at the counter.
SET @sales_channel_sql = IF(
    EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'products' AND COLUMN_NAME = 'sales_channel'
    ),
    'SELECT 1',
    'ALTER TABLE products ADD COLUMN sales_channel ENUM(''ONLINE'',''POS'',''BOTH'') NOT NULL DEFAULT ''BOTH'''
);
PREPARE sales_channel_statement FROM @sales_channel_sql;
EXECUTE sales_channel_statement;
DEALLOCATE PREPARE sales_channel_statement;
