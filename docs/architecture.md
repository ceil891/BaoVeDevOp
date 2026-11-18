# 🏛️ TÀI LIỆU KIẾN TRÚC HỆ THỐNG MINIMART

## 1. Tổng quan Kiến trúc Microservices
Hệ thống MiniMart được thiết kế theo mô hình **Microservices Architecture** với 5 thành phần ứng dụng độc lập, giao tiếp với nhau thông qua HTTP REST API và tuân thủ nguyên tắc **Database-per-Service Pattern**.

```
[ Client / Web / Mobile ]
           │
           │ HTTPS (Let's Encrypt SSL, Port 443 / 80)
           ▼
    ┌──────────────┐
    │ Nginx Proxy  │ (Reverse Proxy, SSL Termination, Port Hardening)
    └──────┬───────┘
           │ HTTP (Port 8080)
           ▼
    ┌──────────────┐
    │ API Gateway  │ (Node.js Express :8080)
    └──────┬───────┘ ── Gắn Trace-ID vào Header: X-Trace-Id
           │
 ┌─────────┼───────────────────────────┐
 │ :8081   │ :8082                     │ :8084
 ▼         ▼                           ▼
┌─────────┐┌──────────┐               ┌──────────────────┐
│ Catalog ││ Customer │               │ Shipping Service │
│ Service ││ Service  │               │ (Từ chối có kiểm │
└────┬────┘└────┬─────┘               │  soát - Root)    │
     │          │                     └────────┬─────────┘
     │          │                              │
     │          │              :8083           │
     │          │     ┌──────────────────────┐ │
     └──────────┼──── │    Order Service     │ ┼─────────┘
                │     │ (Saga Orchestrator)  │
                └──── └──────────┬───────────┘
                                 │
     ┌───────────────────────────┴───────────────────────────┐
     │                PostgreSQL Multi-Database              │
     │  • minimart_catalog_db  (Owner: catalog_user)        │
     │  • minimart_customer_db (Owner: customer_user)       │
     │  • minimart_order_db    (Owner: order_user)          │
     │  • minimart_shipping_db (Owner: shipping_user)       │
     └───────────────────────────────────────────────────────┘
```

---

## 2. Nguyên tắc Database-per-Service & Cách ly phân quyền
Mặc dù 4 cơ sở dữ liệu được vận hành chung trong cùng một container PostgreSQL 16 để tiết kiệm tài nguyên cho VPS 4GB RAM, hệ thống áp dụng các quy chuẩn bảo mật nghiêm ngặt:
- Mỗi service kết nối bằng một **tài khoản người dùng (Database User) riêng**:
  - `catalog-service` ➔ `catalog_user`
  - `customer-service` ➔ `customer_user`
  - `order-service` ➔ `order_user`
  - `shipping-service` ➔ `shipping_user`
- Mọi quyền truy cập chéo database giữa các user bị **thu hồi hoàn toàn (`REVOKE CONNECT ON DATABASE ... FROM PUBLIC`)**.
- Lệnh query chéo (ví dụ: `catalog_user` cố gắng `SELECT` dữ liệu bảng `customers`) sẽ lập tức trả về lỗi:
  ```
  ERROR: permission denied for database minimart_customer_db
  ```

---

## 3. Luồng Nghiệp Vụ Saga 6 Bước & Cơ chế Bù Trừ (Compensating Transactions)

Hệ thống MiniMart áp dụng mô hình **Saga Orchestration** do `order-service` làm điều phối trung tâm:

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant GW as API Gateway
    participant Order as Order Service
    participant Catalog as Catalog Service
    participant Customer as Customer Service
    participant Shipping as Shipping Service

    Client->>GW: POST /api/orders (customerId, productId, qty)
    Note over GW: Inject X-Trace-Id
    GW->>Order: Điều phối đặt hàng (kèm X-Trace-Id)
    
    Order->>Order: Bước 1: Tạo đơn trạng thái PENDING
    
    Order->>Catalog: Bước 2: PUT /api/catalog/products/{id}/reserve
    alt Không đủ tồn kho
        Catalog-->>Order: success: false
        Order->>Order: Bước 6: Huỷ đơn (CANCELLED)
    else Đủ tồn kho
        Catalog-->>Order: success: true (Đã giữ hàng)
    end

    Order->>Customer: Bước 3: PUT /api/customers/{id}/deduct
    alt Không đủ số dư
        Customer-->>Order: success: false
        Order->>Catalog: Bù trừ: Hoàn tồn kho (release)
        Order->>Order: Bước 6: Huỷ đơn (CANCELLED)
    else Đủ số dư
        Customer-->>Order: success: true (Đã trừ tiền)
    end

    Order->>Shipping: Bước 4: POST /api/shipping (orderId, address)
    alt Ngoài vùng giao / Reject Mode = ON
        Note over Shipping: Ghi log WARN (Nguyên nhân gốc - Không exception)
        Shipping-->>Order: accepted: false (REJECTED)
        Note over Order: Ghi log WARN có Exception (+19ms - Hậu quả)
        Order->>Customer: Bước 5: Bồi hoàn 100% tiền (refund)
        Order->>Catalog: Bước 5: Bồi hoàn tồn kho (release)
        Order->>Order: Bước 6: Kết đơn CANCELLED
    else Trong vùng giao
        Shipping-->>Order: accepted: true (CREATED)
        Order->>Order: Bước 6: Kết đơn CONFIRMED
    end

    Order-->>GW: Trả về trạng thái đơn (200 OK)
    GW-->>Client: Phản hồi khách hàng (CONFIRMED hoặc CANCELLED)
```

---

## 4. Kiến trúc Giám sát và Log tập trung (Observability)

### Hai đường mạng tách biệt (Networking Design):
1. **Mạng nội bộ container (`minimart-net`):** Mạng bridge ảo của Docker, phân giải DNS theo tên container (`order-service`, `postgres`, `elasticsearch`,...). Các cổng backend 8081-8084 và 5432 bị đóng kín đối với mạng bên ngoài.
2. **Đường truyền Logging Driver:**
   - Docker daemon thu thập stdout/stderr dạng JSON của các container.
   - Bắn qua port host `127.0.0.1:24224` vào `Fluentd Collector`.
   - Fluentd trích xuất các trường chuẩn ECS (`service.name`, `log.level`, `trace.id`, `message`) và index vào `Elasticsearch` (`minimart-logs-*`).
   - `Kibana` kết nối Elasticsearch trên cổng 5601 để truy vấn và trực quan hoá vết request.
