-- V1__init_customer_tables.sql
-- Khởi tạo bảng customers và customer_idempotency_keys cho customer-service

CREATE TABLE IF NOT EXISTS customers (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(50) NOT NULL DEFAULT 'ROLE_CUSTOMER',
    address VARCHAR(255) NOT NULL,
    wallet_balance NUMERIC(15, 2) NOT NULL
);

CREATE TABLE IF NOT EXISTS customer_idempotency_keys (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(255) NOT NULL UNIQUE,
    customer_id BIGINT NOT NULL,
    operation VARCHAR(50) NOT NULL,
    amount NUMERIC(15, 2) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- Seed initial customers with default password '123456' (BCrypt hash: $2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2)
INSERT INTO customers (id, name, email, password, role, address, wallet_balance)
SELECT 1, 'Nguyễn Văn An', 'an.nguyen@minimart.vn', '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', 'ROLE_CUSTOMER', '123 Tran Hung Dao, District 1, HoChiMinh', 100000000.00
WHERE NOT EXISTS (SELECT 1 FROM customers WHERE id = 1);

INSERT INTO customers (id, name, email, password, role, address, wallet_balance)
SELECT 2, 'Trần Thị Bích', 'bich.tran@minimart.vn', '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', 'ROLE_CUSTOMER', 'Thị trấn Trường Sa, Huyện Trường Sa, Khánh Hòa', 50000000.00
WHERE NOT EXISTS (SELECT 1 FROM customers WHERE id = 2);

INSERT INTO customers (id, name, email, password, role, address, wallet_balance)
SELECT 3, 'Lê Hoàng Nam', 'nam.le@minimart.vn', '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', 'ROLE_CUSTOMER', '456 Hoang Dieu, Hai Chau, Danang', 75000000.00
WHERE NOT EXISTS (SELECT 1 FROM customers WHERE id = 3);

INSERT INTO customers (id, name, email, password, role, address, wallet_balance)
SELECT 4, 'Phạm Minh Đức', 'duc.pham@minimart.vn', '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', 'ROLE_CUSTOMER', '789 Ba Trieu, Hoan Kiem, Hanoi', 120000000.00
WHERE NOT EXISTS (SELECT 1 FROM customers WHERE id = 4);

SELECT setval('customers_id_seq', (SELECT COALESCE(MAX(id), 1) FROM customers));
