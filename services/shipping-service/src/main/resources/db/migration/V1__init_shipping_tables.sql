-- V1__init_shipping_tables.sql
-- Khởi tạo bảng shipments cho shipping-service

CREATE TABLE IF NOT EXISTS shipments (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL,
    customer_address VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL,
    reject_reason TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
