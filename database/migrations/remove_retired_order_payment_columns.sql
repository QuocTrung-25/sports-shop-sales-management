DROP PROCEDURE IF EXISTS remove_retired_order_payment_columns;

DELIMITER $$

CREATE PROCEDURE remove_retired_order_payment_columns()
BEGIN
    DECLARE present_columns TEXT;
    DECLARE populated_checks TEXT;

    SELECT GROUP_CONCAT(CONCAT('DROP COLUMN `', COLUMN_NAME, '`') ORDER BY ORDINAL_POSITION SEPARATOR ', '),
           GROUP_CONCAT(CONCAT('`', COLUMN_NAME, '` IS NOT NULL') ORDER BY ORDINAL_POSITION SEPARATOR ' OR ')
    INTO present_columns, populated_checks
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders'
        AND COLUMN_NAME IN ('momo_attempt', 'momo_pay_url', 'momo_transaction_id', 'vnpay_attempt',
                            'vnpay_created_at', 'vnpay_pay_url', 'vnpay_transaction_id');

    IF present_columns IS NOT NULL THEN
        SET @retired_payment_sql = CONCAT(
            'SELECT EXISTS (SELECT 1 FROM orders WHERE ', populated_checks, ') INTO @retired_payments_populated'
        );
        PREPARE retired_payment_stmt FROM @retired_payment_sql;
        EXECUTE retired_payment_stmt;
        DEALLOCATE PREPARE retired_payment_stmt;

        IF @retired_payments_populated THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'MoMo or VNPAY order data is present. Preserve the payment records before removal.';
        END IF;

        SET @retired_payment_sql = CONCAT('ALTER TABLE orders ', present_columns);
        PREPARE retired_payment_stmt FROM @retired_payment_sql;
        EXECUTE retired_payment_stmt;
        DEALLOCATE PREPARE retired_payment_stmt;
    END IF;
END$$

DELIMITER ;

CALL remove_retired_order_payment_columns();
DROP PROCEDURE remove_retired_order_payment_columns;
