-- Migration V2: Bổ sung liên kết Salespoint Catalog/UniqueInventory và bảng phiếu nhập kho
-- Bảo toàn toàn bộ dữ liệu hiện có trong product_variants (cột stock cũ được CatalogDataInitializer tự đồng bộ sang Salespoint UniqueInventory khi khởi động).

USE sport_store;

-- 1. Liên kết biến thể sang Salespoint Product (Catalog)
-- Nếu cột đã tồn tại trên DB mới chạy init.sql, bỏ qua câu lệnh ALTER này.
ALTER TABLE product_variants
  ADD COLUMN salespoint_product_id VARCHAR(64) NULL UNIQUE;

-- 2. Bảng Salespoint Catalog & UniqueInventory (JPA ddl-auto=update cũng tự tạo nếu chưa có)
CREATE TABLE IF NOT EXISTS product (
  dtype VARCHAR(31) NOT NULL,
  id VARCHAR(255) NOT NULL PRIMARY KEY,
  metric VARCHAR(255),
  name VARCHAR(255),
  price VARCHAR(255),
  brand VARCHAR(100),
  product_type VARCHAR(100),
  size_label VARCHAR(30),
  sku VARCHAR(100) UNIQUE,
  sport VARCHAR(100)
);

CREATE TABLE IF NOT EXISTS product_categories (
  product_id VARCHAR(255) NOT NULL,
  categories VARCHAR(255),
  FOREIGN KEY (product_id) REFERENCES product(id)
);

CREATE TABLE IF NOT EXISTS unique_inventory_item (
  inventory_item_id VARCHAR(255) NOT NULL PRIMARY KEY,
  quantity_amount DECIMAL(19,2),
  quantity_metric VARCHAR(255),
  product_id VARCHAR(255),
  FOREIGN KEY (product_id) REFERENCES product(id)
);

-- 3. Bảng phiếu nhập kho và chi tiết phiếu nhập kho
CREATE TABLE IF NOT EXISTS inventory_imports (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  import_code VARCHAR(40) NOT NULL UNIQUE,
  supplier VARCHAR(200) NOT NULL,
  created_by VARCHAR(100),
  total_cost DECIMAL(15,2) NOT NULL DEFAULT 0,
  note VARCHAR(500),
  idempotency_key VARCHAR(100) UNIQUE,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS inventory_import_items (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  import_id BIGINT NOT NULL,
  variant_id BIGINT NOT NULL,
  quantity INT NOT NULL CHECK (quantity > 0),
  unit_cost DECIMAL(15,2) NOT NULL CHECK (unit_cost >= 0),
  subtotal DECIMAL(15,2) NOT NULL,
  FOREIGN KEY (import_id) REFERENCES inventory_imports(id) ON DELETE CASCADE,
  FOREIGN KEY (variant_id) REFERENCES product_variants(id)
);
