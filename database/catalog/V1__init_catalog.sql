-- V1__init_catalog.sql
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
