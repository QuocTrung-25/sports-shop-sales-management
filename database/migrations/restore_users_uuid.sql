-- Run on a backed-up sport_store schema while its backend is stopped.
-- MariaDB commits ALTER TABLE statements individually.
DROP PROCEDURE IF EXISTS restore_users_uuid;

DELIMITER //
CREATE PROCEDURE restore_users_uuid()
SQL SECURITY INVOKER
restore_ids: BEGIN
    DECLARE lock_name VARCHAR(64);
    DECLARE lock_held INT DEFAULT 0;
    DECLARE user_fk_count INT DEFAULT 0;
    DECLARE expected_fk_count INT DEFAULT 0;
    DECLARE cart_links BIGINT;
    DECLARE customer_links BIGINT;
    DECLARE import_links BIGINT;
    DECLARE seller_links BIGINT;

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        IF lock_held = 1 THEN
            DO RELEASE_LOCK(lock_name);
        END IF;
        RESIGNAL;
    END;

    SET lock_name = CONCAT(DATABASE(), ':users-auto-increment');
    SELECT GET_LOCK(lock_name, 10) INTO lock_held;
    IF COALESCE(lock_held, 0) <> 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Could not acquire the user ID migration lock.';
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME IN ('users', 'customers', 'carts', 'inventory_imports', 'orders')
          AND (LEFT(COLUMN_NAME, 9) = 'restored_' OR LEFT(COLUMN_NAME, 9) = 'migrated_'
               OR COLUMN_NAME = 'previous_numeric_id')
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A user ID migration is incomplete. Check the backup before retrying.';
    END IF;

    SELECT COUNT(*) INTO user_fk_count
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND REFERENCED_TABLE_SCHEMA = DATABASE()
      AND REFERENCED_TABLE_NAME = 'users'
      AND REFERENCED_COLUMN_NAME = 'id';

    SELECT COUNT(*) INTO expected_fk_count
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND REFERENCED_TABLE_SCHEMA = DATABASE()
      AND REFERENCED_TABLE_NAME = 'users'
      AND REFERENCED_COLUMN_NAME = 'id'
      AND (TABLE_NAME, COLUMN_NAME, CONSTRAINT_NAME) IN (
          ('customers', 'user_id', 'fk_customer_user'),
          ('carts', 'user_id', 'fk_cart_user'),
          ('inventory_imports', 'created_by', 'fk_import_user'),
          ('orders', 'seller_id', 'fk_order_seller')
      );

    IF user_fk_count <> 4 OR expected_fk_count <> 4 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Unexpected foreign keys for users.id. No user links were changed.';
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users'
          AND COLUMN_NAME = 'id' AND DATA_TYPE = 'varchar' AND CHARACTER_MAXIMUM_LENGTH = 36
    ) AND NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users' AND COLUMN_NAME = 'legacy_uuid'
    ) THEN
        DO RELEASE_LOCK(lock_name);
        LEAVE restore_ids;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users'
          AND COLUMN_NAME = 'id' AND DATA_TYPE = 'bigint' AND EXTRA LIKE '%auto_increment%'
    ) OR NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users' AND COLUMN_NAME = 'legacy_uuid'
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Expected numeric users.id and the original UUID mapping.';
    END IF;

    -- Orders placed by numeric-only accounts still use the numeric idempotency key.
    IF EXISTS (
        SELECT 1 FROM orders o
        JOIN customers c ON c.id = o.customer_id
        JOIN users u ON u.id = c.user_id
        WHERE o.channel = 'ONLINE' AND u.legacy_uuid IS NULL
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Online orders use numeric-only accounts. Preserve their retry keys before restoring UUIDs.';
    END IF;

    CREATE TEMPORARY TABLE users_uuid_restore_map (
        numeric_id BIGINT NOT NULL PRIMARY KEY,
        uuid VARCHAR(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL UNIQUE
    ) ENGINE = InnoDB;

    INSERT INTO users_uuid_restore_map (numeric_id, uuid)
        SELECT id, COALESCE(legacy_uuid, UUID()) FROM users;

    SELECT COUNT(*) INTO cart_links FROM carts WHERE user_id IS NOT NULL;
    SELECT COUNT(*) INTO customer_links FROM customers WHERE user_id IS NOT NULL;
    SELECT COUNT(*) INTO import_links FROM inventory_imports WHERE created_by IS NOT NULL;
    SELECT COUNT(*) INTO seller_links FROM orders WHERE seller_id IS NOT NULL;

    ALTER TABLE users ADD COLUMN restored_user_id VARCHAR(36) NULL;
    ALTER TABLE customers ADD COLUMN restored_user_id VARCHAR(36) NULL;
    ALTER TABLE carts ADD COLUMN restored_user_id VARCHAR(36) NULL;
    ALTER TABLE inventory_imports ADD COLUMN restored_created_by VARCHAR(36) NULL;
    ALTER TABLE orders ADD COLUMN restored_seller_id VARCHAR(36) NULL;

    UPDATE users u JOIN users_uuid_restore_map ids ON ids.numeric_id = u.id
        SET u.restored_user_id = ids.uuid, u.updated_at = u.updated_at;
    UPDATE customers c JOIN users_uuid_restore_map ids ON ids.numeric_id = c.user_id
        SET c.restored_user_id = ids.uuid, c.updated_at = c.updated_at;
    UPDATE carts c JOIN users_uuid_restore_map ids ON ids.numeric_id = c.user_id
        SET c.restored_user_id = ids.uuid, c.updated_at = c.updated_at;
    UPDATE inventory_imports i JOIN users_uuid_restore_map ids ON ids.numeric_id = i.created_by
        SET i.restored_created_by = ids.uuid;
    UPDATE orders o JOIN users_uuid_restore_map ids ON ids.numeric_id = o.seller_id
        SET o.restored_seller_id = ids.uuid, o.updated_at = o.updated_at;

    IF EXISTS (SELECT 1 FROM users WHERE restored_user_id IS NULL)
        OR cart_links <> (SELECT COUNT(*) FROM carts WHERE restored_user_id IS NOT NULL)
        OR customer_links <> (SELECT COUNT(*) FROM customers WHERE restored_user_id IS NOT NULL)
        OR import_links <> (SELECT COUNT(*) FROM inventory_imports WHERE restored_created_by IS NOT NULL)
        OR seller_links <> (SELECT COUNT(*) FROM orders WHERE restored_seller_id IS NOT NULL) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Some user relationships could not be mapped. Original links are still present.';
    END IF;

    ALTER TABLE customers DROP FOREIGN KEY fk_customer_user;
    ALTER TABLE carts DROP FOREIGN KEY fk_cart_user;
    ALTER TABLE inventory_imports DROP FOREIGN KEY fk_import_user;
    ALTER TABLE orders DROP FOREIGN KEY fk_order_seller;

    ALTER TABLE users CHANGE COLUMN id previous_numeric_id BIGINT NOT NULL;
    ALTER TABLE users
        DROP PRIMARY KEY,
        DROP COLUMN previous_numeric_id,
        DROP COLUMN legacy_uuid,
        CHANGE COLUMN restored_user_id id VARCHAR(36) NOT NULL FIRST,
        ADD PRIMARY KEY (id);

    ALTER TABLE customers DROP COLUMN user_id;
    ALTER TABLE customers
        CHANGE COLUMN restored_user_id user_id VARCHAR(36) NULL AFTER id,
        ADD UNIQUE KEY user_id (user_id),
        ADD CONSTRAINT fk_customer_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL;

    ALTER TABLE carts DROP COLUMN user_id;
    ALTER TABLE carts
        CHANGE COLUMN restored_user_id user_id VARCHAR(36) NOT NULL AFTER id,
        ADD UNIQUE KEY user_id (user_id),
        ADD CONSTRAINT fk_cart_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;

    ALTER TABLE inventory_imports DROP COLUMN created_by;
    ALTER TABLE inventory_imports
        CHANGE COLUMN restored_created_by created_by VARCHAR(36) NOT NULL AFTER supplier_name,
        ADD CONSTRAINT fk_import_user FOREIGN KEY (created_by) REFERENCES users(id);

    ALTER TABLE orders DROP COLUMN seller_id;
    ALTER TABLE orders
        CHANGE COLUMN restored_seller_id seller_id VARCHAR(36) NULL AFTER customer_id,
        ADD CONSTRAINT fk_order_seller FOREIGN KEY (seller_id) REFERENCES users(id) ON DELETE SET NULL;

    DROP TEMPORARY TABLE users_uuid_restore_map;
    DO RELEASE_LOCK(lock_name);
END//
DELIMITER ;

CALL restore_users_uuid();
DROP PROCEDURE restore_users_uuid;
