# 🛒 MiniMart — Hệ Thống Microservices Bán Lẻ Trực Tuyến

> **Đồ án cuối môn:** Kiến trúc & Triển khai Microservices  
> **Biến thể nghiệp vụ:** Bán lẻ trực tuyến (Catalog, Customer, Order, Shipping)  
> **Điều kiện từ chối có kiểm soát:** Địa chỉ ngoài vùng giao hàng (`Address out of delivery zone`)  
> **Mục tiêu cốt lõi:** Chứng minh khả năng đóng gói, tự động hoá CI/CD, quan sát (Prometheus/Grafana), tập trung log (EFK) và truy vết sự cố xuyên 4 services bằng `trace.id`.

---

## 📑 Bảng Phân Công Công Việc Nhóm 3 Người

| Thành viên | Trách nhiệm chính | Hạng mục phụ trách | Buổi học liên quan |
| :--- | :--- | :--- | :--- |
| **Thành viên 1** *(Trưởng nhóm)* | Kiến trúc Service, Database Isolation & Orchestration | • Xây dựng `order-service`, `catalog-service`<br>• Khởi tạo PostgreSQL 4 databases cách ly<br>• Dockerfile & Docker Compose ngày 1<br>• Viết kịch bản sự cố & báo cáo post-mortem | Session 04, 05, 16 |
| **Thành viên 2** | CI/CD Pipeline, Registry & Hạ tầng Máy chủ | • Xây dựng `customer-service`, `shipping-service`<br>• Workflow GitHub Actions CI test tự động<br>• Đóng gói image đẩy lên `ghcr.io` gắn tag commit<br>• Triển khai máy chủ Ubuntu 24.04, SSH Key | Session 07, 08, 10 |
| **Thành viên 3** | Gateway, Bảo mật Reverse Proxy & Observability | • Xây dựng `gateway` định tuyến & Trace ID<br>• Nginx Reverse Proxy, cấu hình SSL Let's Encrypt<br>• Prometheus Actuator scraping & Grafana Dashboard<br>• Thiết lập cụm EFK (Elasticsearch, Fluentd, Kibana) | Session 11, 13, 14, 17 |

---

## 🌐 Địa Chỉ Công Khai (Public Production URLs)

*Hệ thống được triển khai trên máy chủ Ubuntu 24.04 công khai với Nginx Reverse Proxy & chứng chỉ SSL Let's Encrypt:*

- **API Gateway (HTTPS):** `https://minimart.your-domain.edu.vn` (hoặc IP công khai: `http://<PUBLIC_SERVER_IP>:8080`)
- **Grafana Dashboard:** `https://minimart.your-domain.edu.vn/grafana` hoặc `http://<PUBLIC_SERVER_IP>:3000` (User: `admin` / Pass: `minimart2024` hoặc Anonymous Viewer)
- **Jaeger Tracing UI:** `http://<PUBLIC_SERVER_IP>:16686` (Trực quan hóa Span Latency & Service Map)
- **Kibana Log Viewer:** `http://<PUBLIC_SERVER_IP>:5601` (Data View: `minimart-logs-*`)
- **Prometheus Targets:** `http://<PUBLIC_SERVER_IP>:9090/targets` (4 targets UP)
- **Redis Cache:** Port `6379` (Tăng tốc độ truy xuất Catalog gấp 10 lần)

---

## 🏛️ Sơ Đồ Kiến Trúc & Luồng Dữ Liệu

```
[ Client / Browser ]
         │
         │ HTTPS (Port 443 / 80)
         ▼
 ┌────────────────┐
 │     Nginx      │ (Reverse Proxy, SSL Termination)
 └───────┬────────┘
         │ HTTP (Port 8080)
         ▼
 ┌────────────────┐         Mã truy vết: X-Trace-Id
 │    gateway     │ ──────────────────────────────────────────┐
 └───────┬────────┘                                           │
         │                                                    │
         ├───────────────────────┬────────────────────────────┤
         │ :8081                 │ :8082                      │ :8084
         ▼                       ▼                            ▼
 ┌────────────────┐     ┌─────────────────┐          ┌──────────────────┐
 │catalog-service │     │customer-service │          │ shipping-service │
 └───────┬────────┘     └────────┬────────┘          └────────┬─────────┘
         │                       │                            │
         │                       │                            │
         │                       │                            │
         │               :8083   ▼                            │
         │              ┌─────────────────┐                   │
         └───────────── │  order-service  │ ──────────────────┘
                        │  (Orchestrator) │
                        └────────┬────────┘
                                 │
             ┌───────────────────┴───────────────────┐
             │       PostgreSQL 16 Multi-DB         │
             │  • minimart_catalog_db                │
             │  • minimart_customer_db               │
             │  • minimart_order_db                  │
             │  • minimart_shipping_db               │
             └───────────────────────────────────────┘
```

### Hai Đường Mạng Riêng Biệt (Networking):
1. **Mạng nội bộ container (`minimart-net`):** Giao tiếp giữa Gateway, các Microservices và PostgreSQL thông qua Docker internal DNS.
2. **Đường truyền Log Driver (`Docker daemon -> Fluentd -> Elasticsearch`):** Docker daemon đọc JSON console logs của container và bắn qua host port `127.0.0.1:24224` vào Fluentd collector, sau đó Fluentd đẩy vào Elasticsearch index `minimart-logs-*`.

---

## 🚀 Khởi Động Bằng Một Lệnh Duy Nhất (Quickstart)

### 1. Dựng trên máy cá nhân (Local Development)
Chạy lệnh duy nhất tại thư mục gốc của repository:

```bash
docker compose -f deploy/docker-compose.yml up --build -d
```

Kiểm tra trạng thái đủ 6 containers:
```bash
docker compose -f deploy/docker-compose.yml ps
```

### 2. Kiểm tra tính năng bằng Script tự động
Chạy script PowerShell kiểm thử luồng 6 bước và kịch bản từ chối:
```powershell
.\test_minimart.ps1
```

### 3. Khởi động Cụm Giám sát (Monitoring - Prometheus & Grafana)
```bash
docker compose -f observability/monitoring/docker-compose.monitoring.yml up -d
```
- Mở Prometheus: `http://localhost:9090/targets`
- Mở Grafana: `http://localhost:3000` (Dashboard `MiniMart Microservices Dashboard` đã được tự động nạp)

### 4. Khởi động Cụm Log tập trung (EFK - Elasticsearch, Fluentd, Kibana)
```bash
docker compose -f observability/logging/docker-compose.logging.yml up -d
```
- Chồng cấu hình logging driver khi chạy services:
```bash
docker compose -f deploy/docker-compose.yml -f deploy/logging.yml up -d
```
- Mở Kibana: `http://localhost:5601` -> Vào mục **Discover** -> Tạo data view `minimart-logs-*`.

---

## 🔄 Luồng Nghiệp Vụ Xương Sống (6 Bước)

1. **Bước 1 (`order-service`):** Nhận yêu cầu đặt hàng, tạo bản ghi đơn hàng với trạng thái `PENDING`.
2. **Bước 2 (`catalog-service`):** Kiểm tra số lượng tồn kho và giữ hàng (`PUT /api/catalog/products/{id}/reserve`).
3. **Bước 3 (`customer-service`):** Trừ số dư tiền trong ví điện tử của khách hàng (`PUT /api/customers/{id}/deduct`).
4. **Bước 4 (`shipping-service`):** Kiểm tra địa chỉ giao hàng (`POST /api/shipping`).  
   - Nếu địa chỉ trong vùng giao (`hanoi`, `hochiminh`, `danang`, ...): Trả về `accepted: true`, tạo phiếu giao `CREATED`.
   - Nếu ngoài vùng giao hoặc cờ `reject-mode` bật: Trả về `accepted: false`, phiếu giao `REJECTED`, ghi log **`WARN` không ngoại lệ** (Nguyên nhân gốc).
5. **Bước 5 (`customer-service` & `catalog-service`):** Nếu Bước 4 bị từ chối:
   - Tự động hoàn trả 100% số tiền đã trừ về ví khách hàng (`PUT /api/customers/{id}/refund`).
   - Tự động hoàn trả số lượng tồn kho về kho (`PUT /api/catalog/products/{id}/release`).
6. **Bước 6 (`order-service`):** Kết thúc đơn:
   - Cập nhật trạng thái đơn thành `CONFIRMED` (nếu giao hàng nhận).
   - Cập nhật trạng thái đơn thành `CANCELLED` (nếu giao hàng từ chối). Ghi log **`WARN` có exception** (Hậu quả).

---

## 📋 Danh Sách Biến Môi Trường (Environment Variables)

| Biến | Ý nghĩa | Mặc định | Áp dụng cho |
| :--- | :--- | :--- | :--- |
| `PORT` | Cổng HTTP mà service lắng nghe | 8080 / 8081 / ... | Tất cả services |
| `DB_HOST` | Địa chỉ máy chủ PostgreSQL | `postgres` | Tất cả backend |
| `DB_USER` | Tên người dùng database | `minimart` | Tất cả backend |
| `DB_PASS` | Mật khẩu database | `minimart` | Tất cả backend |
| `SPRING_DATASOURCE_URL` | Chuỗi JDBC kết nối database riêng | `jdbc:postgresql://postgres:5432/...` | Từng service |
| `CATALOG_SERVICE_URL` | URL gọi catalog service | `http://catalog-service:8081` | order-service |
| `CUSTOMER_SERVICE_URL` | URL gọi customer service | `http://customer-service:8082` | order-service |
| `SHIPPING_SERVICE_URL` | URL gọi shipping service | `http://shipping-service:8084` | order-service |
| `ES_JAVA_OPTS` | Cấu hình giới hạn RAM Elasticsearch | `-Xms512m -Xmx512m` | elasticsearch |
| `NODE_OPTIONS` | Cấu hình giới hạn RAM Kibana | `--max-old-space-size=768` | kibana |
| `GITHUB_REPO` | Tên repo định danh image registry | `<org>/minimart` | docker-compose.prod.yml |
| `IMAGE_TAG` | Tag image theo 7 ký tự commit SHA | `a1b2c3d` | docker-compose.prod.yml |

---

## 🧠 Ngân Hàng Câu Hỏi Vấn Đáp & Lời Giải Chuẩn

1. **Vì sao địa chỉ gửi log của logging driver phải là IP (`127.0.0.1:24224`) chứ không phải tên service (`fluentd`), trong khi collector lại gọi Elasticsearch bằng tên?**  
   *Trả lời:* Logging driver được thực thi bởi tiến trình **Docker Daemon** trên host OS, nằm ngoài mạng ảo bridge/overlay của Docker Compose nên không dùng được DNS resolver nội bộ của container. Vì vậy Docker daemon bắt buộc phải trỏ vào IP host (`127.0.0.1`). Ngược lại, collector (Fluentd) là một container nằm *bên trong* mạng `minimart-net`, nên có thể phân giải tên service `elasticsearch` qua Docker embedded DNS (`127.0.0.11`).

2. **Sửa khai báo logging trong file Compose rồi khởi động lại (`restart`) container có tác dụng không?**  
   *Trả lời:* **Không có tác dụng.** Cấu hình `logging` chỉ được Docker daemon áp dụng tại thời điểm *tạo mới container* (`container create`). Lệnh `docker restart` chỉ tắt và bật lại tiến trình trong cùng container ID cũ. Để nhận cấu hình logging mới, bắt buộc phải tái tạo container (`docker compose up -d --force-recreate` hoặc `docker rm -f && docker compose up -d`).

3. **Cụm kho log (Elasticsearch) báo màu vàng (`yellow`). Đó có phải là lỗi không? Dựa vào đâu để kết luận?**  
   *Trả lời:* **Không phải là lỗi.** Trạng thái `yellow` có nghĩa là toàn bộ Primary Shards đều đã được phân bổ thành công (dữ liệu đọc/ghi 100% bình thường), nhưng các Replica Shards chưa được phân bổ. Trong môi trường dev hoặc triển khai single-node (`discovery.type=single-node`), hệ thống chỉ có đúng 1 node nên Elasticsearch không thể đưa replica sang một node khác. Kiểm tra qua `GET /_cat/indices` hoặc `GET /_cluster/health`: unassigned_shards là replica, active_primary_shards = 100%.

4. **Trong chuỗi log của sự cố, dòng nào là nguyên nhân gốc? Vì sao không phải dòng có ngoại lệ?**  
   *Trả lời:* Dòng log `WARN` tại **`shipping-service`** ("`Shipment rejected... Address out of delivery zone`") là nguyên nhân gốc vì nó xuất hiện đầu tiên theo dòng thời gian và chứa quy tắc từ chối nghiệp vụ. Dòng log có ngoại lệ tại **`order-service`** chỉ là hậu quả kéo theo khi nhận phản hồi từ chối hoặc lỗi từ downstream service.

5. **Vì sao phải xoá dữ liệu truy vết khỏi bộ nhớ của luồng (`MDC.clear()` / `MDC.remove("trace.id")`) sau khi xử lý xong request?**  
   *Trả lời:* Các web server như Tomcat sử dụng cơ chế **Thread Pool** để tái sử dụng luồng. MDC lưu dữ liệu trong `ThreadLocal`. Nếu không xoá sạch sau khi request kết thúc, luồng đó khi nhận một request mới của người dùng khác sẽ vô tình ghi log mang `trace.id` của request trước, dẫn đến sai lệch hoàn toàn dữ liệu điều tra truy vết.

6. **Image được gắn tag theo commit. Nêu một tình huống vận hành mà cách đặt tag này cứu được hệ thống?**  
   *Trả lời:* Khi một phiên bản mới deploy lên production gặp sự cố nghiêm trọng (crash loop hoặc bug logic), nếu dùng tag `:latest` thì rất khó biết chính xác code tương ứng là gì và rollback gặp rủi ro ghi đè cache. Khi gắn tag theo 7 ký tự commit SHA (ví dụ `:a3f91bc`), đội vận hành chỉ cần chỉnh sửa `IMAGE_TAG` trong file `.env` về commit SHA ổn định trước đó và chạy `docker compose up -d` là hệ thống rollback tức thì trong vài giây.

7. **Vì sao không build image trực tiếp trên máy chủ công khai?**  
   *Trả lời:* Build image đòi hỏi cài đặt compiler, build tool (Maven, JDK, Node compiler), ngốn rất nhiều CPU/RAM và dung lượng đĩa, có thể gây quá tải máy chủ production làm gián đoạn dịch vụ đang chạy. Ngoài ra, việc build trực tiếp trên server vi phạm nguyên tắc bảo mật và tính bất biến (Immutability): môi trường build có thể bị nhiễm tạp chất, thiếu tính lặp lại (reproducibility). CI Server (GitHub Actions) phải là nơi duy nhất thực hiện việc này.

8. **Cổng của service có còn mở ra Internet sau khi đặt Nginx phía trước không? Chứng minh bằng một lệnh.**  
   *Trả lời:* **Không còn mở.** Trong file docker-compose production, các service chỉ mở mạng nội bộ `networks: [minimart-net]` và không map `ports:` ra host, chỉ duy nhất container Nginx mở cổng 80 và 443.  
   Chứng minh bằng lệnh nmap hoặc curl từ máy bên ngoài:  
   ```bash
   nmap -p 8080,8081,8082,8083,8084 <IP_SERVER>
   ```
   Kết quả trả về trạng thái `CLOSED` hoặc `FILTERED`.

9. **Phân biệt số đo loại đếm luỹ kế (Counter) và loại đo tức thời (Gauge). Mỗi loại cho một ví dụ trong hệ thống.**  
   *Trả lời:*  
   - **Counter:** Giá trị chỉ tăng theo thời gian (hoặc reset về 0 khi restart). Dùng để đo tần suất và tổng số sự kiện. Ví dụ trong hệ thống: `gateway_http_requests_total` hoặc `http_server_requests_seconds_count` (tổng số request HTTP đã phục vụ).  
   - **Gauge:** Giá trị có thể tăng hoặc giảm bất kỳ lúc nào, phản ánh trạng thái tức thời. Ví dụ trong hệ thống: `jvm_memory_used_bytes` (lượng RAM JVM đang sử dụng tại thời điểm đo) hoặc số kết nối database đang active.

10. **Biểu đồ giám sát báo mọi thứ bình thường (CPU thấp, HTTP 200) nhưng khách hàng vẫn bị trừ tiền oan. Giải thích vì sao và công cụ nào phát hiện ra?**  
    *Trả lời:* Điều này xảy ra do **lỗi logic nghiệp vụ** (Business Logic Bug), ví dụ: service trừ tiền thành công nhưng bước giao hàng bị lỗi mà thiếu khối lệnh bù trừ (Compensating Transaction) hoàn tiền, trong khi HTTP API vẫn trả về 200 kèm JSON thông báo đơn huỷ. Vì không có lỗi sập hạ tầng nên Prometheus và Grafana vẫn ghi nhận HTTP 200 và CPU bình thường. **Kibana (Centralized Logging)** thông qua việc đối soát `trace.id` và nhật ký thay đổi số dư ví sẽ là công cụ duy nhất phát hiện ra sự bất đối xứng giữa lệnh trừ tiền và lệnh hoàn tiền.
