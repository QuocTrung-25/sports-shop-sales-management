SET @cart_selection_sql = IF(
    EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'cart_items' AND COLUMN_NAME = 'is_selected'
    ),
    'DO 0',
    'ALTER TABLE cart_items ADD COLUMN is_selected BOOLEAN NOT NULL DEFAULT TRUE'
);
PREPARE cart_selection_statement FROM @cart_selection_sql;
EXECUTE cart_selection_statement;
DEALLOCATE PREPARE cart_selection_statement;
