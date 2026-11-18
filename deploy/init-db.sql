-- ============================================================================
-- MINIMART MULTI-DATABASE INITIALIZATION SCRIPT (POSTGRESQL 16)
-- Đảm bảo cách ly 4 databases hoàn toàn với 4 Users riêng biệt
-- Phân quyền nghiêm ngặt: Lệnh truy vấn chéo database sẽ bị từ chối quyền (Permission Denied)
-- ============================================================================

-- 1. TẠO CÁC USER RIÊNG BIỆT
CREATE USER catalog_user WITH PASSWORD 'catalog_pass_2026';
CREATE USER customer_user WITH PASSWORD 'customer_pass_2026';
CREATE USER order_user WITH PASSWORD 'order_pass_2026';
CREATE USER shipping_user WITH PASSWORD 'shipping_pass_2026';

-- 2. TẠO CÁC DATABASE ĐỘC LẬP
CREATE DATABASE minimart_catalog_db OWNER catalog_user;
CREATE DATABASE minimart_customer_db OWNER customer_user;
CREATE DATABASE minimart_order_db OWNER order_user;
CREATE DATABASE minimart_shipping_db OWNER shipping_user;

-- 3. CÁCH LY QUYỀN TRUY CẬP (PREVENT CROSS-DATABASE ACCESS)
-- Mặc định PostgreSQL cho phép PUBLIC connect vào DB mới tạo, ta thu hồi quyền này:
REVOKE CONNECT ON DATABASE minimart_catalog_db FROM PUBLIC;
REVOKE CONNECT ON DATABASE minimart_customer_db FROM PUBLIC;
REVOKE CONNECT ON DATABASE minimart_order_db FROM PUBLIC;
REVOKE CONNECT ON DATABASE minimart_shipping_db FROM PUBLIC;

-- Cấp quyền CONNECT và ALL chỉ cho user sở hữu tương ứng:
GRANT ALL PRIVILEGES ON DATABASE minimart_catalog_db TO catalog_user;
GRANT ALL PRIVILEGES ON DATABASE minimart_customer_db TO customer_user;
GRANT ALL PRIVILEGES ON DATABASE minimart_order_db TO order_user;
GRANT ALL PRIVILEGES ON DATABASE minimart_shipping_db TO shipping_user;

-- Cấp quyền dự phòng cho user quản trị minimart
GRANT ALL PRIVILEGES ON DATABASE minimart_catalog_db TO minimart;
GRANT ALL PRIVILEGES ON DATABASE minimart_customer_db TO minimart;
GRANT ALL PRIVILEGES ON DATABASE minimart_order_db TO minimart;
GRANT ALL PRIVILEGES ON DATABASE minimart_shipping_db TO minimart;

-- ============================================================================
-- 4. KHỞI TẠO BẢNG & SEED DATA CHO CATALOG SERVICE
-- ============================================================================
\connect minimart_catalog_db catalog_user

CREATE TABLE IF NOT EXISTS products (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    price NUMERIC(15, 2) NOT NULL,
    stock INT NOT NULL,
    description TEXT NOT NULL
);

INSERT INTO products (name, price, stock, description) VALUES
('Laptop Gaming ASUS ROG Zephyrus G16', 25000000.00, 15, 'Core Ultra 9, 32GB RAM, RTX 4080 12GB'),
('Điện thoại iPhone 16 Pro Max 256GB', 32000000.00, 20, 'Titanium Sa Mạc, Apple A18 Pro'),
('Bàn phím cơ không dây Keychron Q1 Pro', 4200000.00, 50, 'QMK/VIA Wireless Custom Mechanical Keyboard'),
('Chuột Gaming Logitech G Pro X Superlight 2', 3100000.00, 40, 'Sensor Hero 2, 60g Siêu nhẹ'),
('Màn hình Dell UltraSharp 27 4K U2723QE', 12500000.00, 10, 'IPS Black 4K, USB-C 90W');

-- ============================================================================
-- 5. KHỞI TẠO BẢNG & SEED DATA CHO CUSTOMER SERVICE
-- ============================================================================
\connect minimart_customer_db customer_user

CREATE TABLE IF NOT EXISTS customers (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    address VARCHAR(255) NOT NULL,
    wallet_balance NUMERIC(15, 2) NOT NULL
);

INSERT INTO customers (name, email, address, wallet_balance) VALUES
('Nguyễn Văn An', 'an.nguyen@minimart.vn', '123 Tran Hung Dao, District 1, HoChiMinh', 100000000.00),
('Trần Thị Bích', 'bich.tran@minimart.vn', 'Thị trấn Trường Sa, Huyện Trường Sa, Khánh Hòa', 50000000.00),
('Lê Hoàng Nam', 'nam.le@minimart.vn', '456 Hoang Dieu, Hai Chau, Danang', 75000000.00),
('Phạm Minh Đức', 'duc.pham@minimart.vn', '789 Ba Trieu, Hoan Kiem, Hanoi', 120000000.00);

-- ============================================================================
-- 6. KHỞI TẠO BẢNG CHO ORDER SERVICE
-- ============================================================================
\connect minimart_order_db order_user

CREATE TABLE IF NOT EXISTS orders (
    id BIGSERIAL PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    total_amount NUMERIC(15, 2) NOT NULL,
    status VARCHAR(50) NOT NULL,
    cancel_reason TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE
);

-- ============================================================================
-- 7. KHỞI TẠO BẢNG CHO SHIPPING SERVICE
-- ============================================================================
\connect minimart_shipping_db shipping_user

CREATE TABLE IF NOT EXISTS shipments (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL,
    customer_address VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL,
    reject_reason TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
