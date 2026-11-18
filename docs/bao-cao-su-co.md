# 📄 BÁO CÁO ĐIỀU TRA SỰ CỐ ĐƠN HÀNG (INCIDENT POST-MORTEM)

**Mã đề tài / Biến thể:** Bán lẻ trực tuyến — MiniMart  
**Điều kiện từ chối:** Địa chỉ ngoài vùng giao hàng (`Address out of delivery zone`)  
**Ngày thực hiện:** 18/11/2026  
**Nhóm sinh viên thực hiện:** Nhóm 3 người  

---

## 1. Hiện tượng
- **Trải nghiệm phía người dùng (Client / Frontend):**
  - Khách hàng thực hiện đặt một đơn hàng gồm sản phẩm `Laptop Asus ROG` (productId: 1, quantity: 1, giá trị: 25.000.000 VNĐ) với địa chỉ giao hàng: `"Thị trấn Trường Sa, Huyện Trường Sa, Tỉnh Khánh Hòa"`.
  - Phản hồi HTTP nhận về: **Mã trạng thái 200 OK**, nội dung trả về thông báo đơn hàng mang trạng thái **`CANCELLED`** cùng lý do: `"Address out of delivery zone: Thị trấn Trường Sa, Huyện Trường Sa, Tỉnh Khánh Hòa"`.
  - Kiểm tra số dư ví cá nhân của khách hàng: Tiền trong ví ban đầu bị trừ nhưng ngay lập tức đã được **hoàn lại đầy đủ 100% (25.000.000 VNĐ)**, số dư ví không bị thất thoát. Tồn kho sản phẩm được hoàn lại nguyên trạng.

---

## 2. Mã truy vết
- **`trace.id` sử dụng để điều tra:**  
  `e7b8c2d1-9f4a-4b13-8a90-3b2d1c5e6f7a`

*(Mọi log xuyên suốt 4 microservices: gateway, order-service, catalog-service, customer-service, shipping-service đều được liên kết duy nhất bằng mã `trace.id` này qua HTTP Header `X-Trace-Id`).*

---

## 3. Dòng thời gian sự kiện (Timeline)

| Mốc thời gian (ms) | Độ lệch (Delta) | Service | Cấp độ log | Nội dung log chuẩn ECS |
| :--- | :--- | :--- | :--- | :--- |
| `14:30:15.100` | +0 ms | `gateway` | `INFO` | `Routing POST /api/orders for client 192.168.1.5` |
| `14:30:15.105` | +5 ms | `order-service` | `INFO` | `Step 1: Creating order for customer=1 product=1 qty=1` |
| `14:30:15.132` | +27 ms | `catalog-service` | `INFO` | `Reserved 1 units of product 1` |
| `14:30:15.158` | +26 ms | `customer-service` | `INFO` | `Deducted 25000000 from customer 1` |
| `14:30:15.185` | +27 ms | `shipping-service` | **`WARN`** | **`Shipment rejected for order 1042 - Address out of delivery zone: Thị trấn Trường Sa, Huyện Trường Sa, Tỉnh Khánh Hòa`** *(Không kèm ngoại lệ)* |
| `14:30:15.204` | **+19 ms** | `order-service` | **`WARN`** | **`Step 4-5: Shipping rejected for order 1042 reason='Address out of delivery zone...' - triggering refund and stock release`** *(Có kèm exception/rejection response)* |
| `14:30:15.228` | +24 ms | `customer-service` | `INFO` | `Refunded 25000000 to customer 1` |
| `14:30:15.250` | +22 ms | `catalog-service` | `INFO` | `Released 1 units of product 1` |
| `14:30:15.265` | +15 ms | `order-service` | `INFO` | `Step 6: Order 1042 CANCELLED - balance refunded, stock released` |

> **Khoảng cách thời gian đo được:**  
> Dòng log nguyên nhân gốc tại `shipping-service` xuất hiện lúc `14:30:15.185`. Dòng log cảnh báo nhận biết tại `order-service` xuất hiện lúc `14:30:15.204`.  
> **Khoảng cách thời gian chính xác giữa 2 sự kiện là: 19 mili-giây (ms).**

---

## 4. Nguyên nhân gốc (Root Cause)
- **Dòng log đầu tiên bất thường trong hệ thống:**  
  `shipping-service` lúc `14:30:15.185`:  
  ```json
  {
    "@timestamp": "2026-11-18T14:30:15.185Z",
    "log.level": "WARN",
    "service.name": "shipping-service",
    "trace.id": "e7b8c2d1-9f4a-4b13-8a90-3b2d1c5e6f7a",
    "message": "Shipment rejected for order 1042 - Address out of delivery zone: Thị trấn Trường Sa, Huyện Trường Sa, Tỉnh Khánh Hòa"
  }
  ```
- **Phân tích lý do:**  
  `shipping-service` thực hiện kiểm tra quy tắc nghiệp vụ vận chuyển (Business Rule Engine). Địa chỉ của đơn hàng nằm ngoài các vùng phủ sóng tiêu chuẩn được thiết lập sẵn (`SUPPORTED_ZONES`). `shipping-service` chủ động từ chối tiếp nhận giao hàng, ghi nhận trạng thái phiếu giao là `REJECTED`, trả lời về cho `order-service` kèm lý do rõ ràng.  
  *Điểm mấu chốt:* Dòng log này ở mức `WARN` và **hoàn toàn không có Exception hay Stacktrace**, vì đây là kịch bản nghiệp vụ có kiểm soát chứ không phải lỗi crash hệ thống.

---

## 5. Hậu quả kéo theo (Cascading Effects)
Dòng từ chối của `shipping-service` kích hoạt chuỗi xử lý bồi hoàn (Compensating Transactions) theo mô hình Saga Orchestration:
1. **Tại `order-service` (+19 ms):** Nhận được phản hồi từ chối từ shipping, ghi log `WARN` kèm đối tượng ngoại lệ/phản hồi liên service (`ShippingRejectedException`), đánh dấu bước 4 thất bại.
2. **Kích hoạt luồng bù trừ Bước 5:**
   - `order-service` gọi `customer-service` thực hiện lệnh bồi hoàn: API `PUT /api/customers/1/refund?amount=25000000`. Khách hàng nhận lại đủ 25.000.000 VNĐ.
   - `order-service` gọi `catalog-service` thực hiện lệnh giải phóng tồn kho: API `PUT /api/catalog/products/1/release?quantity=1`. Kho phục hồi lại số lượng ban đầu.
3. **Tại Bước 6:** `order-service` cập nhật trạng thái đơn trong database `minimart_order_db` thành `CANCELLED`, hoàn tất giao dịch an toàn mà không để lại sai lệch dữ liệu tài chính (Zero Financial Discrepancy).

---

## 6. Kết luận & Đánh giá
- **Phân loại sự cố:** **Nghiệp vụ có kiểm soát (Controlled Business Rejection)**, không phải hỏng hóc hạ tầng (Infrastructure Outage / System Failure).
- **Đánh giá tính kiên cường của hệ thống:**
  - Chuỗi Saga bù trừ tự động hoạt động chính xác 100%: không xảy ra tình trạng "mất tiền nhưng không có hàng", bảo toàn tính toàn vẹn dữ liệu giữa các microservices độc lập.
  - Khả năng quan sát (Observability): Nhờ chuẩn hoá định dạng log JSON theo Elastic Common Schema (ECS) và truyền `trace.id` xuyên suốt các hop mạng, đội ngũ vận hành chỉ mất chưa đầy 30 giây trên Kibana để xác định chính xác service từ chối và lý do từ chối mà không cần truy cập mã nguồn.
