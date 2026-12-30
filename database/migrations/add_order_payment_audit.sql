-- Preserve existing order/payment data while recording future staff payment confirmations.
SET @payment_confirmed_by_ddl = IF(
    EXISTS (SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders' AND COLUMN_NAME = 'payment_confirmed_by'),
    'DO 0', 'ALTER TABLE orders ADD COLUMN payment_confirmed_by BIGINT NULL'
);
PREPARE payment_confirmed_by_stmt FROM @payment_confirmed_by_ddl;
EXECUTE payment_confirmed_by_stmt;
DEALLOCATE PREPARE payment_confirmed_by_stmt;

SET @payment_confirmed_at_ddl = IF(
    EXISTS (SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders' AND COLUMN_NAME = 'payment_confirmed_at'),
    'DO 0', 'ALTER TABLE orders ADD COLUMN payment_confirmed_at TIMESTAMP NULL'
);
PREPARE payment_confirmed_at_stmt FROM @payment_confirmed_at_ddl;
EXECUTE payment_confirmed_at_stmt;
DEALLOCATE PREPARE payment_confirmed_at_stmt;

SET @payment_confirmed_by_fk_ddl = IF(
    EXISTS (SELECT 1 FROM information_schema.TABLE_CONSTRAINTS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders'
              AND CONSTRAINT_NAME = 'fk_order_payment_confirmed_by' AND CONSTRAINT_TYPE = 'FOREIGN KEY'),
    'DO 0', CONCAT('ALTER TABLE orders ADD CONSTRAINT fk_order_payment_confirmed_by ',
                   'FOREIGN KEY (payment_confirmed_by) REFERENCES users(id) ON DELETE SET NULL')
);
PREPARE payment_confirmed_by_fk_stmt FROM @payment_confirmed_by_fk_ddl;
EXECUTE payment_confirmed_by_fk_stmt;
DEALLOCATE PREPARE payment_confirmed_by_fk_stmt;
