SET @sepay_ddl = IF(
    EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE()
            AND TABLE_NAME = 'orders' AND COLUMN_NAME = 'sepay_invoice'),
    'DO 0', 'ALTER TABLE orders ADD COLUMN sepay_invoice VARCHAR(32) NULL UNIQUE'
);
PREPARE sepay_stmt FROM @sepay_ddl;
EXECUTE sepay_stmt;
DEALLOCATE PREPARE sepay_stmt;

SET @sepay_ddl = IF(
    EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE()
            AND TABLE_NAME = 'orders' AND COLUMN_NAME = 'sepay_transaction_id'),
    'DO 0', 'ALTER TABLE orders ADD COLUMN sepay_transaction_id VARCHAR(80) NULL UNIQUE'
);
PREPARE sepay_stmt FROM @sepay_ddl;
EXECUTE sepay_stmt;
DEALLOCATE PREPARE sepay_stmt;
