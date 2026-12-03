-- ============================================================================
-- MINIMART DATABASE PATCH SCRIPT
-- Đồng bộ hóa schema cho các môi trường đã có sẵn dữ liệu hoặc volume cũ
-- Chạy: docker exec -i minimart-postgres psql -U minimart < scripts/patch-db.sql
-- ============================================================================

-- 1. CATALOG DB PATCH
\connect minimart_catalog_db catalog_user

CREATE TABLE IF NOT EXISTS catalog_idempotency_keys (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(255) NOT NULL UNIQUE,
    product_id BIGINT NOT NULL,
    operation VARCHAR(50) NOT NULL,
    quantity INT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- 2. CUSTOMER DB PATCH
\connect minimart_customer_db customer_user

ALTER TABLE customers ADD COLUMN IF NOT EXISTS password VARCHAR(255) DEFAULT '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2';
ALTER TABLE customers ADD COLUMN IF NOT EXISTS role VARCHAR(50) DEFAULT 'ROLE_CUSTOMER';

-- Cập nhật mật khẩu mẫu nếu chưa có
UPDATE customers 
SET password = '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2' 
WHERE password IS NULL;

CREATE TABLE IF NOT EXISTS customer_idempotency_keys (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(255) NOT NULL UNIQUE,
    customer_id BIGINT NOT NULL,
    operation VARCHAR(50) NOT NULL,
    amount NUMERIC(15, 2) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- 3. ORDER DB PATCH
\connect minimart_order_db order_user

ALTER TABLE orders ALTER COLUMN product_id DROP NOT NULL;
ALTER TABLE orders ALTER COLUMN quantity DROP NOT NULL;

CREATE TABLE IF NOT EXISTS order_items (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_name VARCHAR(255),
    unit_price NUMERIC(15, 2) NOT NULL,
    quantity INT NOT NULL,
    subtotal NUMERIC(15, 2) NOT NULL
);

CREATE TABLE IF NOT EXISTS cart_items (
    id BIGSERIAL PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT uk_customer_product UNIQUE (customer_id, product_id)
);

-- 4. SHIPPING DB PATCH
\connect minimart_shipping_db shipping_user

CREATE TABLE IF NOT EXISTS shipments (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL,
    customer_address VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL,
    reject_reason TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

\echo '=== MINIMART DATABASE PATCH COMPLETED SUCCESSFULLY ==='
