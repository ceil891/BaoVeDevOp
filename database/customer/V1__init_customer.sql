-- V1__init_customer.sql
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
