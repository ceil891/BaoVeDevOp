# 📖 TÀI LIỆU ENDPOINTS API MINIMART

Mọi request từ Client đều đi qua **API Gateway** (`http://localhost:8080` hoặc `https://domain-cua-nhom`).  
Gateway tự động sinh mã `X-Trace-Id` (UUIDv4) nếu Client không truyền lên và gán vào Response Header để tiện theo dõi.

---

## 1. Catalog Service (`/api/catalog`)

### `GET /api/catalog/products`
- **Mục đích:** Lấy danh sách toàn bộ sản phẩm đang bán kèm tồn kho.
- **Phản hồi mẫu:**
  ```json
  [
    {
      "id": 1,
      "name": "Laptop Gaming ASUS ROG Zephyrus G16",
      "price": 25000000.00,
      "stock": 15,
      "description": "Core Ultra 9, 32GB RAM, RTX 4080 12GB"
    }
  ]
  ```

### `PUT /api/catalog/products/{id}/reserve?quantity={qty}`
- **Mục đích:** Giữ số lượng tồn kho cho đơn hàng (Bước 2 của Saga).
- **Header:** `X-Trace-Id: <uuid>`
- **Phản hồi thành công:** `{"success": true, "message": "Stock reserved"}`
- **Phản hồi hết hàng:** `{"success": false, "message": "Insufficient stock"}`

### `PUT /api/catalog/products/{id}/release?quantity={qty}`
- **Mục đích:** Giải phóng và hoàn trả tồn kho khi giao dịch bị huỷ (Bù trừ Bước 5).

---

## 2. Customer Service (`/api/customers`)

### `GET /api/customers/{id}`
- **Mục đích:** Lấy thông tin khách hàng, địa chỉ và số dư ví.
- **Phản hồi mẫu:**
  ```json
  {
    "id": 1,
    "name": "Nguyễn Văn An",
    "email": "an.nguyen@minimart.vn",
    "address": "123 Tran Hung Dao, District 1, HoChiMinh",
    "walletBalance": 100000000.00
  }
  ```

### `PUT /api/customers/{id}/deduct?amount={amount}`
- **Mục đích:** Trừ tiền ví khách hàng (Bước 3 của Saga).
- **Header:** `X-Trace-Id: <uuid>`
- **Phản hồi:** `{"success": true, "message": "Balance deducted"}`

### `PUT /api/customers/{id}/refund?amount={amount}`
- **Mục đích:** Hoàn lại tiền ví cho khách khi đơn bị từ chối (Bù trừ Bước 5).
- **Header:** `X-Trace-Id: <uuid>`
- **Phản hồi:** `{"success": true, "message": "Balance refunded"}`

---

## 3. Shipping Service (`/api/shipping`)

### `POST /api/shipping`
- **Mục đích:** Lập phiếu giao hàng hoặc từ chối nếu địa chỉ ngoài vùng phủ sóng (Bước 4).
- **Request Body:**
  ```json
  {
    "orderId": 101,
    "address": "123 Tran Hung Dao, District 1, HoChiMinh"
  }
  ```
- **Phản hồi Thành công (Trong vùng):**
  ```json
  {
    "accepted": true,
    "shipmentId": 1,
    "shipmentStatus": "CREATED"
  }
  ```
- **Phản hồi Từ chối (Ngoài vùng hoặc reject-mode=true):**
  ```json
  {
    "accepted": false,
    "reason": "Address out of delivery zone: Thị trấn Trường Sa, Huyện Trường Sa, Khánh Hòa",
    "shipmentStatus": "REJECTED"
  }
  ```

### `PUT /api/shipping/reject-mode?enabled={true|false}`
- **Mục đích:** Bật/tắt có kiểm soát điều kiện từ chối giao hàng để phục vụ kịch bản demo và điều tra sự cố.

---

## 4. Order Service (`/api/orders`) — Orchestrator

### `POST /api/orders`
- **Mục đích:** Tạo đơn hàng mới và thực hiện điều phối toàn bộ chuỗi Saga 6 bước.
- **Request Body:**
  ```json
  {
    "customerId": 1,
    "productId": 1,
    "quantity": 1
  }
  ```
- **Header tuỳ chọn:** `X-Trace-Id: e7b8c2d1-9f4a-4b13-8a90-3b2d1c5e6f7a`
- **Phản hồi Thành công:**
  ```json
  {
    "id": 1,
    "customerId": 1,
    "productId": 1,
    "quantity": 1,
    "totalAmount": 25000000.00,
    "status": "CONFIRMED",
    "cancelReason": null,
    "createdAt": "2026-11-18T10:00:00"
  }
  ```
- **Phản hồi Bị từ chối (HTTP 200 kèm CANCELLED):**
  ```json
  {
    "id": 2,
    "customerId": 2,
    "productId": 1,
    "quantity": 1,
    "totalAmount": 25000000.00,
    "status": "CANCELLED",
    "cancelReason": "Address out of delivery zone: Thị trấn Trường Sa, Huyện Trường Sa, Khánh Hòa",
    "createdAt": "2026-11-18T10:05:00"
  }
  ```
