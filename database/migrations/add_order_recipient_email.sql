SET @order_email_sql = IF(
    EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders' AND COLUMN_NAME = 'recipient_email'
    ),
    'DO 0',
    'ALTER TABLE orders ADD COLUMN recipient_email VARCHAR(150) NULL AFTER recipient_phone'
);
PREPARE order_email_statement FROM @order_email_sql;
EXECUTE order_email_statement;
DEALLOCATE PREPARE order_email_statement;
