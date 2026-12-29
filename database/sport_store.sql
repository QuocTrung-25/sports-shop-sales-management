CREATE DATABASE IF NOT EXISTS sport_store
CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;

USE sport_store;
SET NAMES utf8mb4;

-- 1. Bảng Tài khoản & Phân quyền (Ánh xạ Salespoint UserAccount)
CREATE TABLE users (
    id VARCHAR(36) PRIMARY KEY, -- Hỗ trợ UUID của Salespoint UserAccountIdentifier
    username VARCHAR(100) NOT NULL UNIQUE,
    email VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    phone VARCHAR(20),
    role ENUM('ROLE_CUSTOMER', 'ROLE_SELLER', 'ROLE_ADMIN') NOT NULL DEFAULT 'ROLE_CUSTOMER',
    is_active BOOLEAN NOT NULL DEFAULT TRUE, -- Hỗ trợ khóa/mở khóa tài khoản (/admin/users)
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- 2. Bảng Hồ sơ Khách hàng & Hạng thành viên (Mở rộng từ users hoặc khách vãng lai tại POS)
CREATE TABLE customers (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) UNIQUE NULL, -- NULL nếu nhân viên POS tạo nhanh khách mới bằng SĐT
    full_name VARCHAR(150) NOT NULL,
    phone VARCHAR(20) NOT NULL UNIQUE,
    address TEXT,
    membership_tier ENUM('STANDARD', 'SILVER', 'GOLD') NOT NULL DEFAULT 'STANDARD',
    total_spent DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_customer_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
);

-- 3. Bảng Danh mục Môn thể thao (Bóng đá, Cầu lông, Gym...)
CREATE TABLE sports (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    description TEXT
);

INSERT INTO sports (name) VALUES
    ('Bóng đá'), ('Bóng rổ'), ('Bóng chuyền'), ('Cầu lông'), ('Tennis'), ('Pickleball');

CREATE TABLE brands (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE
);

INSERT INTO brands (name) VALUES ('NIKE'), ('ADIDAS'), ('PUMA'), ('MIZUNO'), ('ZOCKER');

-- 4. Bảng Sản phẩm gốc (Ánh xạ Salespoint SportProduct)
CREATE TABLE products (
    id VARCHAR(36) PRIMARY KEY, -- Hỗ trợ ProductIdentifier
    name VARCHAR(200) NOT NULL,
    brand VARCHAR(100) NOT NULL,
    sport_id BIGINT NOT NULL,
    category ENUM('CLOTHING', 'BALL', 'EQUIPMENT', 'ACCESSORY', 'SHOES') NOT NULL,
    base_price DECIMAL(15, 2) NOT NULL,
    description TEXT,
    image_url VARCHAR(500),
    is_active BOOLEAN NOT NULL DEFAULT TRUE, -- Hỗ trợ ngừng kinh doanh (/admin/products)
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_product_sport FOREIGN KEY (sport_id) REFERENCES sports(id),
    CONSTRAINT fk_product_brand FOREIGN KEY (brand) REFERENCES brands(name) ON UPDATE CASCADE
);

-- Danh sách sản phẩm yêu thích theo tài khoản
CREATE TABLE favorite_products (
    user_id VARCHAR(36) NOT NULL,
    product_id VARCHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id, product_id),
    CONSTRAINT fk_favorite_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_favorite_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Bảng Biến thể Kích cỡ sản phẩm (S/M/L/XL, Size 5...)
-- Tách riêng để quản lý tồn kho chính xác từng size tại /shop/product/:id và /seller/pos
CREATE TABLE product_variants (
    id VARCHAR(36) PRIMARY KEY,
    product_id VARCHAR(36) NOT NULL,
    sku VARCHAR(50) NOT NULL UNIQUE,
    size_label VARCHAR(30) NOT NULL, -- VD: 'S', 'M', 'L', 'XL', 'Size 5', 'FreeSize'
    price_override DECIMAL(15, 2) NULL, -- NULL thì lấy theo base_price của products
    CONSTRAINT fk_variant_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
    UNIQUE KEY uk_product_size (product_id, size_label)
);

-- 6. Bảng Tồn kho thực tế (Ánh xạ Salespoint UniqueInventoryItem)
CREATE TABLE inventory (
    id VARCHAR(36) PRIMARY KEY,
    variant_id VARCHAR(36) NOT NULL UNIQUE,
    quantity INT NOT NULL DEFAULT 0 CHECK (quantity >= 0),
    min_stock_threshold INT NOT NULL DEFAULT 5, -- Cảnh báo sắp hết hàng (/admin/inventory & Dashboard)
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_inventory_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE CASCADE
);

-- 7. Bảng Phiếu nhập kho (Restock Header - /admin/inventory)
CREATE TABLE inventory_imports (
    id VARCHAR(36) PRIMARY KEY,
    import_code VARCHAR(30) NOT NULL UNIQUE,
    supplier_name VARCHAR(200) NOT NULL,
    created_by VARCHAR(36) NOT NULL, -- Admin thực hiện nhập kho
    total_cost DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    note TEXT,
    imported_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_import_user FOREIGN KEY (created_by) REFERENCES users(id)
);

-- 8. Bảng Chi tiết Phiếu nhập kho (Lịch sử lô hàng nhập)
CREATE TABLE inventory_import_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    import_id VARCHAR(36) NOT NULL,
    variant_id VARCHAR(36) NOT NULL,
    quantity_added INT NOT NULL CHECK (quantity_added > 0),
    unit_cost DECIMAL(15, 2) NOT NULL, -- Đơn giá nhập
    subtotal DECIMAL(15, 2) GENERATED ALWAYS AS (quantity_added * unit_cost) STORED,
    CONSTRAINT fk_import_item_header FOREIGN KEY (import_id) REFERENCES inventory_imports(id) ON DELETE CASCADE,
    CONSTRAINT fk_import_item_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id)
);

-- 9. Bảng Giỏ hàng Online (Lưu giỏ hàng bền vững cho ROLE_CUSTOMER)
CREATE TABLE carts (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL UNIQUE,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_cart_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- 10. Bảng Chi tiết Giỏ hàng
CREATE TABLE cart_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    cart_id VARCHAR(36) NOT NULL,
    variant_id VARCHAR(36) NOT NULL,
    quantity INT NOT NULL CHECK (quantity > 0),
    is_selected BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_cart_item_cart FOREIGN KEY (cart_id) REFERENCES carts(id) ON DELETE CASCADE,
    CONSTRAINT fk_cart_item_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE CASCADE,
    UNIQUE KEY uk_cart_variant (cart_id, variant_id)
);

-- 11. Bảng Đơn hàng / Hóa đơn (Hỗ trợ cả kênh ONLINE và POS - Ánh xạ Salespoint Order)
CREATE TABLE orders (
    id VARCHAR(36) PRIMARY KEY, -- Hỗ trợ OrderIdentifier
    order_code VARCHAR(30) NOT NULL UNIQUE,
    channel ENUM('ONLINE', 'POS') NOT NULL, -- Tách doanh thu POS & Online trên Dashboard
    customer_id VARCHAR(36) NULL, -- Khách hàng mua (nếu có)
    seller_id VARCHAR(36) NULL, -- Nhân viên bán tại quầy hoặc người duyệt đơn online
    
    -- Thông tin giao nhận (Bắt buộc cho đơn ONLINE)
    recipient_name VARCHAR(150) NOT NULL,
    recipient_phone VARCHAR(20) NOT NULL,
    recipient_email VARCHAR(150),
    shipping_address TEXT,
    note TEXT,
    
    -- Thanh toán & Trạng thái
    payment_method ENUM('COD', 'CASH', 'TRANSFER') NOT NULL,
    payment_status ENUM('UNPAID', 'PAID') NOT NULL DEFAULT 'UNPAID',
    sepay_invoice VARCHAR(32) NULL UNIQUE,
    sepay_transaction_id VARCHAR(80) NULL UNIQUE,
    status ENUM('PENDING', 'CONFIRMED', 'COMPLETED', 'CANCELLED') NOT NULL DEFAULT 'PENDING',
    stock_deducted_at_checkout BOOLEAN NOT NULL DEFAULT FALSE,
    
    -- Tiền hàng
    subtotal_amount DECIMAL(15, 2) NOT NULL,
    discount_amount DECIMAL(15, 2) NOT NULL DEFAULT 0.00, -- Giảm giá tại quầy POS hoặc theo hạng thành viên
    total_amount DECIMAL(15, 2) NOT NULL,
    
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    CONSTRAINT chk_orders_payment_status CHECK (payment_status IN ('UNPAID', 'PAID')),
    CONSTRAINT fk_order_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE SET NULL,
    CONSTRAINT fk_order_seller FOREIGN KEY (seller_id) REFERENCES users(id) ON DELETE SET NULL
);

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

CREATE TABLE sepay_checkout_sessions (
    invoice VARCHAR(32) PRIMARY KEY,
    buyer_id VARCHAR(36) NOT NULL,
    total_amount DECIMAL(15, 2) NOT NULL,
    snapshot MEDIUMTEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 12. Bảng Chi tiết Đơn hàng (Ánh xạ Salespoint OrderLine)
CREATE TABLE order_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id VARCHAR(36) NOT NULL,
    variant_id VARCHAR(36) NOT NULL,
    product_name_snapshot VARCHAR(200) NOT NULL, -- Lưu tên SP tại thời điểm mua tránh lệch lịch sử khi sửa tên SP
    size_label_snapshot VARCHAR(30) NOT NULL,
    quantity INT NOT NULL CHECK (quantity > 0),
    unit_price DECIMAL(15, 2) NOT NULL, -- Giá bán thực tế tại thời điểm đặt
    line_total DECIMAL(15, 2) GENERATED ALWAYS AS (quantity * unit_price) STORED,
    CONSTRAINT fk_order_item_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_order_item_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id)
);

-- 13. Chỉ mục (Indexes) tối ưu truy vấn tìm kiếm & báo cáo
CREATE INDEX idx_products_filter ON products(sport_id, category, brand, is_active);
CREATE INDEX idx_orders_channel_status_date ON orders(channel, status, created_at);
CREATE INDEX idx_orders_customer ON orders(customer_id);
CREATE INDEX idx_inventory_low_stock ON inventory(quantity, min_stock_threshold);

CREATE TABLE IF NOT EXISTS product_reviews (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id VARCHAR(36) NOT NULL,
    product_id VARCHAR(36) NOT NULL,
    user_id VARCHAR(36) NOT NULL,
    rating TINYINT NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_review_order_product UNIQUE (order_id, product_id),
    CONSTRAINT fk_review_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_review_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
    CONSTRAINT fk_review_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_review_product (product_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS order_support_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id VARCHAR(36) NOT NULL,
    sender_id VARCHAR(36),
    from_staff BOOLEAN NOT NULL,
    content VARCHAR(1000) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_support_message_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_support_message_sender FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_support_messages_order (order_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
