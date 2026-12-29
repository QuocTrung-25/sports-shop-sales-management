SET @payment_status_ddl = IF(
    EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'orders'
          AND COLUMN_NAME = 'payment_status'
    ),
    'SELECT 1',
    'ALTER TABLE orders ADD COLUMN payment_status VARCHAR(16) NOT NULL DEFAULT ''UNPAID'''
);
PREPARE payment_status_stmt FROM @payment_status_ddl;
EXECUTE payment_status_stmt;
DEALLOCATE PREPARE payment_status_stmt;

UPDATE orders
SET payment_status = 'PAID'
WHERE status = 'COMPLETED'
  AND payment_status = 'UNPAID'
  AND (channel = 'POS' OR (channel = 'ONLINE' AND payment_method = 'COD'));
