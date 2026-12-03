-- V1__init_catalog_tables.sql
-- Khởi tạo bảng products và catalog_idempotency_keys cho catalog-service

CREATE TABLE IF NOT EXISTS products (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    price NUMERIC(15, 2) NOT NULL,
    stock INT NOT NULL,
    description TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS catalog_idempotency_keys (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(255) NOT NULL UNIQUE,
    product_id BIGINT NOT NULL,
    operation VARCHAR(50) NOT NULL,
    quantity INT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- Seed initial products if table is empty
INSERT INTO products (id, name, price, stock, description)
SELECT 1, 'Laptop Gaming ASUS ROG Zephyrus G16', 25000000.00, 15, 'Core Ultra 9, 32GB RAM, RTX 4080 12GB'
WHERE NOT EXISTS (SELECT 1 FROM products WHERE id = 1);

INSERT INTO products (id, name, price, stock, description)
SELECT 2, 'Điện thoại iPhone 16 Pro Max 256GB', 32000000.00, 20, 'Titanium Sa Mạc, Apple A18 Pro'
WHERE NOT EXISTS (SELECT 1 FROM products WHERE id = 2);

INSERT INTO products (id, name, price, stock, description)
SELECT 3, 'Bàn phím cơ không dây Keychron Q1 Pro', 4200000.00, 50, 'QMK/VIA Wireless Custom Mechanical Keyboard'
WHERE NOT EXISTS (SELECT 1 FROM products WHERE id = 3);

INSERT INTO products (id, name, price, stock, description)
SELECT 4, 'Chuột Gaming Logitech G Pro X Superlight 2', 3100000.00, 40, 'Sensor Hero 2, 60g Siêu nhẹ'
WHERE NOT EXISTS (SELECT 1 FROM products WHERE id = 4);

INSERT INTO products (id, name, price, stock, description)
SELECT 5, 'Màn hình Dell UltraSharp 27 4K U2723QE', 12500000.00, 10, 'IPS Black 4K, USB-C 90W'
WHERE NOT EXISTS (SELECT 1 FROM products WHERE id = 5);

SELECT setval('products_id_seq', (SELECT COALESCE(MAX(id), 1) FROM products));
