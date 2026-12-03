# 📖 TÀI LIỆU ENDPOINTS API MINIMART

Mọi request từ Client đều đi qua **API Gateway** (`http://localhost:8080` hoặc `https://domain-cua-nhom`).  
Gateway tự động sinh mã `X-Trace-Id` (UUIDv4) nếu Client không truyền lên và gán vào Response Header để tiện theo dõi.

---

## 0. Authentication Service (`/api/auth`)

### `POST /api/auth/register`
- **Mục đích:** Đăng ký tài khoản người dùng mới. Khách hàng mới được tặng sẵn 1.000.000 VND trong ví điện tử.
- **Request Body:**
  ```json
  {
    "name": "Nguyễn Văn Mới",
    "email": "moi.nguyen@minimart.vn",
    "password": "Password123!",
    "address": "123 Le Loi, District 1, HoChiMinh"
  }
  ```
- **Phản hồi mẫu (201 Created):**
  ```json
  {
    "token": "eyJhbGciOiJIUzI1NiJ9...",
    "customerId": 5,
    "name": "Nguyễn Văn Mới",
    "email": "moi.nguyen@minimart.vn",
    "role": "ROLE_CUSTOMER",
    "address": "123 Le Loi, District 1, HoChiMinh",
    "walletBalance": 1000000.00
  }
  ```

### `POST /api/auth/login`
- **Mục đích:** Đăng nhập và nhận JWT token để gọi các API được bảo vệ (như đặt hàng, xem ví).
- **Request Body:**
  ```json
  {
    "email": "an.nguyen@minimart.vn",
    "password": "123456"
  }
  ```
- **Phản hồi mẫu (200 OK):**
  ```json
  {
    "token": "eyJhbGciOiJIUzI1NiJ9...",
    "customerId": 1,
    "name": "Nguyễn Văn An",
    "email": "an.nguyen@minimart.vn",
    "role": "ROLE_CUSTOMER",
    "address": "123 Tran Hung Dao, District 1, HoChiMinh",
    "walletBalance": 100000000.00
  }
  ```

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
- **Yêu cầu Xác thực:** Bắt buộc có Header `Authorization: Bearer <JWT_TOKEN>`. Gateway sẽ tự động trích xuất `customerId` từ token để chuyển cho `order-service`, ngăn chặn triệt để hành vi giả mạo ID người khác.
- **Request Body (Hỗ trợ Đơn nhiều mặt hàng hoặc Đơn 1 sản phẩm):**
  - **Dạng 1: Đơn nhiều mặt hàng (Multi-Item):**
    ```json
    {
      "items": [
        { "productId": 1, "quantity": 1 },
        { "productId": 3, "quantity": 2 }
      ]
    }
    ```
  - **Dạng 2: Đơn 1 sản phẩm (Tương thích ngược):**
    ```json
    {
      "productId": 1,
      "quantity": 1
    }
    ```
- **Headers:** 
  - `Authorization: Bearer <token>` (Bắt buộc)
  - `X-Trace-Id: <uuid>` (Tuỳ chọn)
- **Phản hồi Thành công (kèm danh sách `items`):**
  ```json
  {
    "id": 1,
    "customerId": 1,
    "productId": 1,
    "quantity": 1,
    "totalAmount": 33400000.00,
    "status": "CONFIRMED",
    "items": [
      { "id": 1, "productId": 1, "productName": "Laptop Gaming ASUS ROG Zephyrus G16", "unitPrice": 25000000.00, "quantity": 1, "subtotal": 25000000.00 },
      { "id": 2, "productId": 3, "productName": "Bàn phím cơ không dây Keychron Q1 Pro", "unitPrice": 4200000.00, "quantity": 2, "subtotal": 8400000.00 }
    ],
    "cancelReason": null,
    "createdAt": "2026-11-23T10:00:00"
  }
  ```

---

## 5. Giỏ Hàng & Checkout (`/api/orders/cart`, `/api/orders/checkout`)

Mọi thao tác Giỏ hàng đều yêu cầu Header `Authorization: Bearer <token>`.

### `GET /api/orders/cart`
- **Mục đích:** Xem chi tiết giỏ hàng hiện tại của người dùng, tự động tính tổng tiền tạm tính.

### `POST /api/orders/cart`
- **Mục đích:** Thêm sản phẩm vào giỏ hoặc tăng số lượng món đã có.
- **Request Body:** `{"productId": 1, "quantity": 2}`

### `DELETE /api/orders/cart/{productId}`
- **Mục đích:** Xóa một mặt hàng khỏi giỏ.

### `DELETE /api/orders/cart`
- **Mục đích:** Xóa toàn bộ giỏ hàng.

### `POST /api/orders/checkout`
- **Mục đích:** Thanh toán toàn bộ giỏ hàng theo chuỗi Saga 6 bước. Khi hoàn tất thành công (`CONFIRMED`), giỏ hàng tự động được dọn sạch.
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
