-- Tạo 4 database tách biệt cho MiniMart
-- Mỗi database có user riêng để đảm bảo cách ly hoàn toàn

-- Tạo databases
CREATE DATABASE minimart_catalog_db;
CREATE DATABASE minimart_customer_db;
CREATE DATABASE minimart_order_db;
CREATE DATABASE minimart_shipping_db;

-- Tạo user chung (minimart) quyền trên từng database
\connect minimart_catalog_db
GRANT ALL PRIVILEGES ON DATABASE minimart_catalog_db TO minimart;

\connect minimart_customer_db
GRANT ALL PRIVILEGES ON DATABASE minimart_customer_db TO minimart;

\connect minimart_order_db
GRANT ALL PRIVILEGES ON DATABASE minimart_order_db TO minimart;

\connect minimart_shipping_db
GRANT ALL PRIVILEGES ON DATABASE minimart_shipping_db TO minimart;
