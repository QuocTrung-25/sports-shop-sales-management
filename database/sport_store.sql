CREATE DATABASE IF NOT EXISTS sport_store
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE sport_store;
SET NAMES utf8mb4;

-- =====================================================
-- Schema hợp nhất cho cài đặt mới và nâng cấp sport_store hiện có.
-- Không xóa bảng hoặc dữ liệu; dữ liệu nghiệp vụ dùng ID số, Salespoint
-- lưu ProductIdentifier riêng và đồng bộ tồn kho từ bảng inventory.
-- =====================================================

CREATE TABLE IF NOT EXISTS users (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(100) NOT NULL UNIQUE,
  email VARCHAR(150) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  full_name VARCHAR(150) NOT NULL,
  phone VARCHAR(20) NULL,
  role ENUM('ROLE_CUSTOMER','ROLE_SELLER','ROLE_ADMIN') NOT NULL DEFAULT 'ROLE_CUSTOMER',
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS customers (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NULL UNIQUE,
  full_name VARCHAR(150) NOT NULL,
  phone VARCHAR(20) NOT NULL UNIQUE,
  address TEXT NULL,
  membership_tier ENUM('STANDARD','SILVER','GOLD') NOT NULL DEFAULT 'STANDARD',
  total_spent DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_customer_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sports (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL UNIQUE,
  description TEXT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO sports (name, description) VALUES
  ('Bóng đá', 'Dụng cụ và trang phục bóng đá'),
  ('Cầu lông', 'Vợt, cầu và phụ kiện cầu lông'),
  ('Chạy bộ', 'Giày và phụ kiện chạy bộ'),
  ('Bóng rổ', 'Dụng cụ bóng rổ'),
  ('Bóng chuyền', 'Dụng cụ và trang phục bóng chuyền'),
  ('Tennis', 'Vợt và phụ kiện tennis'),
  ('Pickleball', 'Vợt và phụ kiện pickleball')
ON DUPLICATE KEY UPDATE id = sports.id;

CREATE TABLE IF NOT EXISTS brands (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL UNIQUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO brands (name) VALUES
  ('NIKE'), ('ADIDAS'), ('PUMA'), ('MIZUNO'), ('ZOCKER')
ON DUPLICATE KEY UPDATE id = brands.id;

CREATE TABLE IF NOT EXISTS suppliers (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(200) NOT NULL UNIQUE,
  phone VARCHAR(30) NULL,
  email VARCHAR(150) NULL,
  address VARCHAR(500) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS products (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(200) NOT NULL,
  brand VARCHAR(100) NOT NULL,
  sport_id BIGINT NOT NULL,
  category ENUM('CLOTHING','BALL','EQUIPMENT','ACCESSORY','SHOES') NOT NULL,
  base_price DECIMAL(15,2) NOT NULL,
  seller_id BIGINT NULL,
  sales_channel ENUM('ONLINE','POS','BOTH') NOT NULL DEFAULT 'BOTH',
  description TEXT NULL,
  image_url VARCHAR(500) NULL,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_product_sport FOREIGN KEY (sport_id) REFERENCES sports(id),
  CONSTRAINT fk_product_seller FOREIGN KEY (seller_id) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT fk_product_brand FOREIGN KEY (brand) REFERENCES brands(name) ON UPDATE CASCADE,
  INDEX idx_products_filter (sport_id, category, brand, is_active),
  INDEX idx_products_seller_active (seller_id, is_active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS product_variants (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  product_id BIGINT NOT NULL,
  sku VARCHAR(50) NOT NULL UNIQUE,
  size_label VARCHAR(30) NOT NULL,
  price_override DECIMAL(15,2) NULL,
  salespoint_product_id VARCHAR(64) NULL UNIQUE,
  CONSTRAINT fk_variant_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
  UNIQUE KEY uk_product_size (product_id, size_label)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS supplier_products (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  supplier_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_supplier_product_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers(id) ON DELETE CASCADE,
  CONSTRAINT fk_supplier_product_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
  UNIQUE KEY uk_supplier_product (supplier_id, product_id),
  INDEX idx_supplier_products_product (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS inventory (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  variant_id BIGINT NOT NULL UNIQUE,
  quantity INT NOT NULL DEFAULT 0 CHECK (quantity >= 0),
  min_stock_threshold INT NOT NULL DEFAULT 5,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_inventory_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE CASCADE,
  INDEX idx_inventory_low_stock (quantity, min_stock_threshold)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS inventory_imports (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  import_code VARCHAR(30) NOT NULL UNIQUE,
  supplier_id BIGINT NULL,
  supplier_name VARCHAR(200) NOT NULL,
  supplier VARCHAR(200) NOT NULL,
  created_by BIGINT NOT NULL,
  total_cost DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  note TEXT NULL,
  idempotency_key VARCHAR(100) NULL UNIQUE,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  imported_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_import_user FOREIGN KEY (created_by) REFERENCES users(id),
  CONSTRAINT fk_import_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers(id) ON DELETE SET NULL,
  INDEX idx_inventory_import_supplier (supplier_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS inventory_import_items (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  import_id BIGINT NOT NULL,
  variant_id BIGINT NOT NULL,
  quantity_added INT NOT NULL CHECK (quantity_added > 0),
  quantity INT NOT NULL,
  unit_cost DECIMAL(15,2) NOT NULL,
  subtotal DECIMAL(15,2) GENERATED ALWAYS AS (quantity_added * unit_cost) STORED,
  CONSTRAINT fk_import_item_header FOREIGN KEY (import_id) REFERENCES inventory_imports(id) ON DELETE CASCADE,
  CONSTRAINT fk_import_item_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS carts (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL UNIQUE,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_cart_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS cart_items (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  cart_id BIGINT NOT NULL,
  variant_id BIGINT NOT NULL,
  quantity INT NOT NULL CHECK (quantity > 0),
  is_selected BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT fk_cart_item_cart FOREIGN KEY (cart_id) REFERENCES carts(id) ON DELETE CASCADE,
  CONSTRAINT fk_cart_item_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE CASCADE,
  UNIQUE KEY uk_cart_variant (cart_id, variant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS orders (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  order_code VARCHAR(30) NOT NULL UNIQUE,
  channel ENUM('ONLINE','POS') NOT NULL,
  customer_id BIGINT NULL,
  seller_id BIGINT NULL,
  recipient_name VARCHAR(150) NOT NULL,
  recipient_phone VARCHAR(20) NOT NULL,
  recipient_email VARCHAR(150) NULL,
  shipping_address TEXT NULL,
  note TEXT NULL,
  payment_method ENUM('COD','CASH','TRANSFER') NOT NULL,
  payment_status ENUM('UNPAID','PAID') NOT NULL DEFAULT 'UNPAID',
  sepay_invoice VARCHAR(32) NULL UNIQUE,
  sepay_transaction_id VARCHAR(80) NULL UNIQUE,
  stock_deducted_at_checkout BOOLEAN NOT NULL DEFAULT FALSE,
  status ENUM('PENDING','CONFIRMED','COMPLETED','CANCELLED') NOT NULL DEFAULT 'PENDING',
  subtotal_amount DECIMAL(15,2) NOT NULL,
  discount_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  total_amount DECIMAL(15,2) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT chk_orders_payment_status CHECK (payment_status IN ('UNPAID','PAID')),
  CONSTRAINT fk_order_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE SET NULL,
  CONSTRAINT fk_order_seller FOREIGN KEY (seller_id) REFERENCES users(id) ON DELETE SET NULL,
  INDEX idx_orders_channel_status_date (channel, status, created_at),
  INDEX idx_orders_customer (customer_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS order_items (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  order_id BIGINT NOT NULL,
  variant_id BIGINT NOT NULL,
  product_name_snapshot VARCHAR(200) NOT NULL,
  size_label_snapshot VARCHAR(30) NOT NULL,
  quantity INT NOT NULL CHECK (quantity > 0),
  unit_price DECIMAL(15,2) NOT NULL,
  base_price_snapshot DECIMAL(15,2) NULL,
  line_total DECIMAL(15,2) GENERATED ALWAYS AS (quantity * unit_price) STORED,
  CONSTRAINT fk_order_item_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
  CONSTRAINT fk_order_item_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS favorite_products (
  user_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (user_id, product_id),
  CONSTRAINT fk_favorite_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_favorite_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS order_support_messages (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  order_id BIGINT NOT NULL,
  sender_id BIGINT NULL,
  from_staff BOOLEAN NOT NULL,
  content VARCHAR(1000) NOT NULL,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_support_message_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
  CONSTRAINT fk_support_message_sender FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE SET NULL,
  INDEX idx_support_messages_order (order_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS product_reviews (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  order_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  rating TINYINT NOT NULL CHECK (rating BETWEEN 1 AND 5),
  comment VARCHAR(1000) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_review_order_product UNIQUE (order_id, product_id),
  CONSTRAINT fk_review_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
  CONSTRAINT fk_review_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
  CONSTRAINT fk_review_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_review_product (product_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sepay_checkout_sessions (
  invoice VARCHAR(32) NOT NULL PRIMARY KEY,
  buyer_id BIGINT NOT NULL,
  total_amount DECIMAL(15,2) NOT NULL,
  snapshot MEDIUMTEXT NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Bang legacy co trong ban dump thu hai, giu lai de tranh mat schema
-- neu code cu van dang tham chieu.
CREATE TABLE IF NOT EXISTS categories (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sport_products (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(150) NOT NULL,
  type VARCHAR(100) NULL,
  sport VARCHAR(100) NULL,
  brand VARCHAR(100) NULL,
  image_url VARCHAR(500) NULL,
  description TEXT NULL,
  base_price DECIMAL(12,2) NOT NULL,
  active BOOLEAN DEFAULT TRUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Salespoint Framework 8 Catalog and inventory tables.
CREATE TABLE IF NOT EXISTS product (
  dtype VARCHAR(31) NOT NULL,
  product_id VARCHAR(255) NOT NULL PRIMARY KEY,
  metric TINYINT NULL,
  name VARCHAR(255) NULL,
  price VARCHAR(255) NULL,
  brand VARCHAR(100) NULL,
  product_type VARCHAR(100) NULL,
  size_label VARCHAR(30) NULL,
  sku VARCHAR(100) NULL UNIQUE,
  sport VARCHAR(100) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS product_categories (
  product_product_id VARCHAR(255) NOT NULL,
  categories VARCHAR(255) NULL,
  CONSTRAINT fk_salespoint_category_product FOREIGN KEY (product_product_id) REFERENCES product(product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS multi_inventory_item (
  inventory_item_id VARCHAR(255) NOT NULL PRIMARY KEY,
  quantity_amount DECIMAL(38,2) NULL,
  quantity_metric TINYINT NULL,
  product_product_id VARCHAR(255) NULL,
  CONSTRAINT fk_salespoint_multi_inventory_product FOREIGN KEY (product_product_id) REFERENCES product(product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS unique_inventory_item (
  inventory_item_id VARCHAR(255) NOT NULL PRIMARY KEY,
  quantity_amount DECIMAL(38,2) NULL,
  quantity_metric TINYINT NULL,
  product_product_id VARCHAR(255) NULL UNIQUE,
  CONSTRAINT fk_salespoint_unique_inventory_product FOREIGN KEY (product_product_id) REFERENCES product(product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Idempotent upgrades for databases that already contain an older sport_store schema.
DROP PROCEDURE IF EXISTS sport_store_ensure_column;
DROP PROCEDURE IF EXISTS sport_store_ensure_index;
DROP PROCEDURE IF EXISTS sport_store_ensure_foreign_key;
DELIMITER $$
CREATE PROCEDURE sport_store_ensure_column(
  IN p_table_name VARCHAR(64),
  IN p_column_name VARCHAR(64),
  IN p_column_definition VARCHAR(1000)
)
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = p_table_name
      AND COLUMN_NAME = p_column_name
  ) THEN
    SET @sport_store_ddl = CONCAT(
      'ALTER TABLE `', p_table_name, '` ADD COLUMN `', p_column_name, '` ', p_column_definition
    );
    PREPARE sport_store_stmt FROM @sport_store_ddl;
    EXECUTE sport_store_stmt;
    DEALLOCATE PREPARE sport_store_stmt;
  END IF;
END$$

CREATE PROCEDURE sport_store_ensure_index(
  IN p_table_name VARCHAR(64),
  IN p_index_name VARCHAR(64),
  IN p_column_name VARCHAR(64),
  IN p_index_definition VARCHAR(1000)
)
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = p_table_name
      AND (
        INDEX_NAME = p_index_name
        OR (COLUMN_NAME = p_column_name AND SEQ_IN_INDEX = 1 AND NON_UNIQUE = 0)
      )
  ) THEN
    SET @sport_store_ddl = CONCAT('ALTER TABLE `', p_table_name, '` ADD ', p_index_definition);
    PREPARE sport_store_stmt FROM @sport_store_ddl;
    EXECUTE sport_store_stmt;
    DEALLOCATE PREPARE sport_store_stmt;
  END IF;
END$$

CREATE PROCEDURE sport_store_ensure_foreign_key(
  IN p_table_name VARCHAR(64),
  IN p_constraint_name VARCHAR(64),
  IN p_foreign_key_definition VARCHAR(1000)
)
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.TABLE_CONSTRAINTS
    WHERE CONSTRAINT_SCHEMA = DATABASE()
      AND TABLE_NAME = p_table_name
      AND CONSTRAINT_NAME = p_constraint_name
      AND CONSTRAINT_TYPE = 'FOREIGN KEY'
  ) THEN
    SET @sport_store_ddl = CONCAT(
      'ALTER TABLE `', p_table_name, '` ADD CONSTRAINT `', p_constraint_name, '` ',
      p_foreign_key_definition
    );
    PREPARE sport_store_stmt FROM @sport_store_ddl;
    EXECUTE sport_store_stmt;
    DEALLOCATE PREPARE sport_store_stmt;
  END IF;
END$$
DELIMITER ;

CALL sport_store_ensure_column('products', 'seller_id', 'BIGINT NULL');
CALL sport_store_ensure_column(
  'products', 'sales_channel',
  'ENUM(''ONLINE'',''POS'',''BOTH'') NOT NULL DEFAULT ''BOTH'''
);
CALL sport_store_ensure_column(
  'product_variants', 'salespoint_product_id', 'VARCHAR(64) NULL'
);
CALL sport_store_ensure_column('orders', 'recipient_email', 'VARCHAR(150) NULL');
CALL sport_store_ensure_column(
  'orders', 'payment_status', 'ENUM(''UNPAID'',''PAID'') NOT NULL DEFAULT ''UNPAID'''
);
CALL sport_store_ensure_column('orders', 'sepay_invoice', 'VARCHAR(32) NULL');
CALL sport_store_ensure_column('orders', 'sepay_transaction_id', 'VARCHAR(80) NULL');
CALL sport_store_ensure_column(
  'orders', 'stock_deducted_at_checkout', 'BOOLEAN NOT NULL DEFAULT FALSE'
);
CALL sport_store_ensure_column('order_items', 'base_price_snapshot', 'DECIMAL(15,2) NULL');
CALL sport_store_ensure_column('cart_items', 'is_selected', 'BOOLEAN NOT NULL DEFAULT TRUE');
CALL sport_store_ensure_column('inventory_imports', 'supplier_id', 'BIGINT NULL');
CALL sport_store_ensure_column(
  'inventory_imports', 'supplier_name', 'VARCHAR(200) NOT NULL DEFAULT '''''
);
CALL sport_store_ensure_column('inventory_imports', 'idempotency_key', 'VARCHAR(100) NULL');
CALL sport_store_ensure_column(
  'inventory_imports', 'imported_at', 'TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP'
);
CALL sport_store_ensure_column(
  'inventory_import_items', 'quantity_added', 'INT NOT NULL DEFAULT 0'
);
CALL sport_store_ensure_column(
  'inventory_import_items', 'subtotal',
  'DECIMAL(15,2) GENERATED ALWAYS AS (quantity_added * unit_cost) STORED'
);

DROP PROCEDURE sport_store_ensure_column;

ALTER TABLE products
  MODIFY COLUMN category ENUM('CLOTHING','BALL','EQUIPMENT','ACCESSORY','SHOES') NOT NULL,
  MODIFY COLUMN image_url VARCHAR(500) NULL;

INSERT INTO brands (name)
SELECT DISTINCT brand
FROM products
WHERE brand IS NOT NULL AND TRIM(brand) <> ''
ON DUPLICATE KEY UPDATE id = brands.id;

UPDATE inventory_imports
SET supplier_name = supplier
WHERE supplier_name = '' AND supplier IS NOT NULL AND supplier <> '';

INSERT INTO suppliers (name)
SELECT DISTINCT TRIM(supplier_name)
FROM inventory_imports
WHERE supplier_name IS NOT NULL AND TRIM(supplier_name) <> ''
ON DUPLICATE KEY UPDATE id = suppliers.id;

UPDATE inventory_imports i
JOIN suppliers s ON s.name = TRIM(i.supplier_name)
SET i.supplier_id = s.id
WHERE i.supplier_id IS NULL;

CALL sport_store_ensure_index(
  'products', 'idx_products_seller_active', 'seller_id',
  'INDEX idx_products_seller_active (seller_id, is_active)'
);
CALL sport_store_ensure_index(
  'product_variants', 'salespoint_product_id', 'salespoint_product_id',
  'UNIQUE INDEX salespoint_product_id (salespoint_product_id)'
);
CALL sport_store_ensure_index(
  'orders', 'sepay_invoice', 'sepay_invoice',
  'UNIQUE INDEX sepay_invoice (sepay_invoice)'
);
CALL sport_store_ensure_index(
  'orders', 'sepay_transaction_id', 'sepay_transaction_id',
  'UNIQUE INDEX sepay_transaction_id (sepay_transaction_id)'
);
CALL sport_store_ensure_index(
  'inventory_imports', 'idx_inventory_import_supplier', 'supplier_id',
  'INDEX idx_inventory_import_supplier (supplier_id)'
);
CALL sport_store_ensure_index(
  'inventory_imports', 'idempotency_key', 'idempotency_key',
  'UNIQUE INDEX idempotency_key (idempotency_key)'
);

CALL sport_store_ensure_foreign_key(
  'products', 'fk_product_seller',
  'FOREIGN KEY (seller_id) REFERENCES users(id) ON DELETE SET NULL'
);
CALL sport_store_ensure_foreign_key(
  'products', 'fk_product_brand',
  'FOREIGN KEY (brand) REFERENCES brands(name) ON UPDATE CASCADE'
);
CALL sport_store_ensure_foreign_key(
  'inventory_imports', 'fk_import_supplier',
  'FOREIGN KEY (supplier_id) REFERENCES suppliers(id) ON DELETE SET NULL'
);

DROP PROCEDURE sport_store_ensure_index;
DROP PROCEDURE sport_store_ensure_foreign_key;

START TRANSACTION;

INSERT INTO supplier_products (supplier_id, product_id)
SELECT DISTINCT i.supplier_id, v.product_id
FROM inventory_imports i
JOIN inventory_import_items ii ON ii.import_id = i.id
JOIN product_variants v ON v.id = ii.variant_id
WHERE i.supplier_id IS NOT NULL
ON DUPLICATE KEY UPDATE product_id = supplier_products.product_id;

UPDATE inventory_import_items
SET quantity_added = quantity
WHERE quantity_added = 0 AND quantity > 0;

UPDATE orders
SET payment_status = 'PAID'
WHERE status = 'COMPLETED' AND payment_status = 'UNPAID'
  AND (channel = 'POS' OR (channel = 'ONLINE' AND payment_method = 'COD'));

UPDATE product_variants v
JOIN product p ON p.sku = v.sku
SET v.salespoint_product_id = p.product_id
WHERE v.salespoint_product_id IS NULL;

UPDATE product p
JOIN product_variants v ON v.salespoint_product_id = p.product_id
SET p.dtype = 'SportCatalogItem'
WHERE p.dtype = 'Product';

UPDATE product
SET metric = 4
WHERE metric IS NULL OR metric <> 4;

UPDATE product
SET price = CONCAT('VND ', TRIM(price))
WHERE price IS NOT NULL
  AND TRIM(price) <> ''
  AND price NOT LIKE 'VND %';

INSERT INTO unique_inventory_item (
  inventory_item_id,
  quantity_amount,
  quantity_metric,
  product_product_id
)
SELECT UUID(), COALESCE(i.quantity, 0), 4, p.product_id
FROM product_variants v
JOIN product p ON p.product_id = v.salespoint_product_id
LEFT JOIN inventory i ON i.variant_id = v.id
LEFT JOIN unique_inventory_item ui ON ui.product_product_id = p.product_id
WHERE ui.product_product_id IS NULL;

UPDATE inventory i
JOIN product_variants v ON v.id = i.variant_id
JOIN unique_inventory_item ui ON ui.product_product_id = v.salespoint_product_id
SET i.quantity = CAST(ui.quantity_amount AS SIGNED)
WHERE ui.quantity_amount IS NOT NULL
  AND ui.quantity_metric = 4;

COMMIT;

DROP TRIGGER IF EXISTS orders_require_payment_before_insert;
DROP TRIGGER IF EXISTS orders_require_payment_before_update;
DELIMITER $$
CREATE TRIGGER orders_require_payment_before_insert
BEFORE INSERT ON orders FOR EACH ROW
BEGIN
  IF NEW.channel = 'ONLINE' AND NEW.status = 'COMPLETED' AND NEW.payment_status <> 'PAID' THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Online orders must be paid before completion';
  END IF;
END$$

CREATE TRIGGER orders_require_payment_before_update
BEFORE UPDATE ON orders FOR EACH ROW
BEGIN
  IF NEW.channel = 'ONLINE' AND NEW.status = 'COMPLETED' AND NEW.payment_status <> 'PAID'
     AND (OLD.channel <> NEW.channel OR OLD.status <> NEW.status OR OLD.payment_status <> NEW.payment_status) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Online orders must be paid before completion';
  END IF;
END$$
DELIMITER ;
