SET @payment_enum_previous_mode = @@SESSION.sql_mode;
SET SESSION sql_mode = IF(FIND_IN_SET('STRICT_ALL_TABLES', @@SESSION.sql_mode),
    @@SESSION.sql_mode, CONCAT_WS(',', NULLIF(@@SESSION.sql_mode, ''), 'STRICT_ALL_TABLES'));

SET @payment_enum_ddl = CONCAT(
    'ALTER TABLE orders MODIFY COLUMN payment_status ENUM(''UNPAID'', ''PAID'') NOT NULL DEFAULT ''UNPAID''',
    IF(EXISTS (
        SELECT 1 FROM information_schema.TABLE_CONSTRAINTS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders'
            AND CONSTRAINT_NAME = 'chk_orders_payment_status' AND CONSTRAINT_TYPE = 'CHECK'
    ), '', ', ADD CONSTRAINT chk_orders_payment_status CHECK (payment_status IN (''UNPAID'', ''PAID''))')
);
PREPARE payment_enum_stmt FROM @payment_enum_ddl;
EXECUTE payment_enum_stmt;
DEALLOCATE PREPARE payment_enum_stmt;
SET SESSION sql_mode = @payment_enum_previous_mode;
