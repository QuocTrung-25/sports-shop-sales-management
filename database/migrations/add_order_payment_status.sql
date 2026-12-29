SET @payment_ddl = IF(
    EXISTS (SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders' AND COLUMN_NAME = 'payment_status'),
    'DO 0', 'ALTER TABLE orders ADD COLUMN payment_status ENUM(''UNPAID'', ''PAID'') NOT NULL DEFAULT ''UNPAID'''
);
PREPARE payment_stmt FROM @payment_ddl;
EXECUTE payment_stmt;
DEALLOCATE PREPARE payment_stmt;

-- Earlier POS sales and completed COD orders represent collected payments.
UPDATE orders SET payment_status = 'PAID'
WHERE status = 'COMPLETED' AND payment_status = 'UNPAID'
  AND (channel = 'POS' OR (channel = 'ONLINE' AND payment_method = 'COD'));
