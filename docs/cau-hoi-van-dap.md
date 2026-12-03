# 🎓 BỘ CÂU HỎI VẤN ĐÁP VÀ ĐÁP ÁN CHUẨN — MINIMART
> **Dành cho buổi vấn đáp cuối kỳ môn:** Kiến trúc & Triển khai Microservices  
> **Thời lượng vấn đáp:** 10 phút / nhóm (Giảng viên chọn ngẫu nhiên 3 câu bất kỳ).

---

### Câu 1: Vì sao địa chỉ gửi log của logging driver phải là địa chỉ IP chứ không phải tên service, trong khi collector lại gọi kho log bằng tên?
- **Trả lời:**
  - **Với Docker daemon (Logging driver):** Docker daemon chạy ở mức host của máy chủ hệ điều hành, nằm **bên ngoài mạng nội bộ container (`minimart-net`)**. Do đó, Docker daemon không sử dụng được cơ chế phân giải tên miền nội bộ (Docker Embedded DNS). Vì vậy, tham số `fluentd-address` bắt buộc phải là địa chỉ IP của host (thường là `127.0.0.1:24224`).
  - **Với Collector (Fluentd):** Fluentd container lại được gắn **bên trong mạng `minimart-net`**, do đó nó tận dụng được Docker DNS nội bộ để phân giải và gửi dữ liệu tới kho log bằng tên service (ví dụ: `http://elasticsearch:9200`).

---

### Câu 2: Sửa khai báo logging trong file Compose rồi khởi động lại container có tác dụng không? Giải thích theo vòng đời container.
- **Trả lời:**
  - **Không có tác dụng nếu chỉ dùng lệnh `docker compose restart`.**
  - **Giải thích:** Khai báo `logging` (driver và options) được Docker gắn cố định vào cấu hình cấu trúc container tại thời điểm **tạo container (`docker create`)**. Lệnh `restart` chỉ gửi tín hiệu dừng (`SIGTERM`/`SIGKILL`) rồi chạy lại tiến trình (`docker start`) trên container cũ chứ không tạo lại container, nên cấu hình logging driver không thay đổi.
  - **Cách xử lý:** Bắt buộc phải recreate container bằng lệnh:
    ```bash
    docker compose up -d --force-recreate
    ```

---

### Câu 3: Cụm kho log báo màu vàng (Yellow status). Đó là lỗi hay không? Dựa vào đâu để kết luận?
- **Trả lời:**
  - **Không phải lỗi hỏng hóc hệ thống.**
  - **Giải thích:** Trạng thái `yellow` trong Elasticsearch có nghĩa là: **Tất cả các Primary Shards đều đang hoạt động và đọc/ghi bình thường**, nhưng có một số **Replica Shards chưa được phân bổ (unassigned)**.
  - **Dựa vào đâu kết luận:** Do hệ thống MiniMart triển khai Elasticsearch dạng **Single-Node cluster (1 node duy nhất)**, trong khi mặc định Elasticsearch cấu hình `number_of_replicas = 1`. Một node không thể chứa cả Primary và Replica của cùng một shard trên chính nó. Dữ liệu hoàn toàn an toàn và cluster vẫn phục vụ 100% tính năng. Để chuyển sang màu xanh (`green`), chỉ cần đặt:
    ```bash
    curl -X PUT "localhost:9200/*/_settings" -H 'Content-Type: application/json' -d'{"index": {"number_of_replicas": 0}}'
    ```

---

### Câu 4: Trong chuỗi log của sự cố, dòng nào là nguyên nhân gốc? Vì sao không phải dòng có ngoại lệ?
- **Trả lời:**
  - **Dòng nguyên nhân gốc:** Là dòng log tại **`shipping-service`** ở mức **`WARN` (không kèm ngoại lệ)** thông báo: `"Shipment rejected for order ... - Address out of delivery zone: ..."`.
  - **Vì sao không phải dòng có ngoại lệ:**
    - `shipping-service` chủ động từ chối theo đúng luật nghiệp vụ (Business Rule) khi địa chỉ ngoài vùng giao. Nó hoàn toàn không bị crash hay sinh ngoại lệ.
    - Dòng log có Exception tại `order-service` chỉ là **hậu quả kéo theo (Cascading Consequence)** khi nhận kết quả từ chối từ shipping và kích hoạt luồng bù trừ Saga. Nếu kết luận dòng exception là nguyên nhân gốc là sai lệch bản chất nhân quả.

---

### Câu 5: Vì sao phải xoá dữ liệu truy vết khỏi bộ nhớ của luồng sau khi xử lý xong request?
- **Trả lời:**
  - **Lý do (Thread Pooling & Context Leak):** Trong các ứng dụng Java Spring Boot, server sử dụng cơ chế **Thread Pool** (ví dụ Tomcat worker threads) để tái sử dụng luồng nhằm tối ưu hiệu năng. Mã truy vết `trace.id` được lưu trong **MDC (Mapped Diagnostic Context)** — bản chất là một `ThreadLocal`.
  - Nếu không gọi `MDC.remove("trace.id")` trong khối `finally`, khi luồng đó được phân bổ để phục vụ một request mới của người dùng khác, nó sẽ mang theo mã `trace.id` cũ. Điều này gây ra hiện tượng **ô nhiễm log (Log Pollution)**, khiến dữ liệu của các request khác nhau bị trộn lẫn, làm sai lệch hoàn toàn quá trình điều tra sự cố.

---

### Câu 6: Image được gắn tag theo commit. Nêu một tình huống vận hành mà cách đặt tag này cứu được hệ thống.
- **Trả lời:**
  - **Tình huống Rollback tức thì khi phát hiện lỗi nghiêm trọng trên Production:**
  - Giả sử bản build vừa deploy bị lỗi rò rỉ bộ nhớ hoặc lỗi logic nghiêm trọng. Nếu dùng tag chung chung như `latest`, ta sẽ không biết phiên bản ổn định trước đó là commit nào và phải mất thời gian build lại mã nguồn.
  - Khi gắn tag bằng 7 ký tự commit SHA (ví dụ: `a1b2c3d`), ta chỉ việc đổi biến môi trường `IMAGE_TAG=e8f9a0b` (commit ngay trước đó đã được kiểm chứng an toàn) trong file `.env` và chạy:
    ```bash
    docker compose -f docker-compose.prod.yml up -d
    ```
  - Hệ thống rollback về phiên bản cũ chỉ trong vòng vài giây mà không cần biên dịch hay can thiệp vào mã nguồn.

---

### Câu 7: Vì sao không build image trực tiếp trên máy chủ công khai?
- **Trả lời:**
  1. **Tiết kiệm tài nguyên máy chủ:** Quá trình build image (Maven compile, tải dependency, chạy compiler) tiêu tốn rất nhiều CPU và RAM (dễ gây nghẽn hoặc kích hoạt OOM Killer hạ sát các container đang chạy như Elasticsearch).
  2. **Bảo mật mã nguồn:** Không cần cài đặt Git, JDK, Maven hay lưu trữ mã nguồn gốc (Source Code) trên máy chủ công khai, giảm thiểu rủi ro khi máy chủ bị thâm nhập.
  3. **Tính nhất quán (Immutability):** Đảm bảo image chạy trên máy chủ là image đã được kiểm thử pass 100% trên GitHub Actions CI, tránh rủi ro "chạy trên máy tôi thì được mà lên server thì lỗi".

---

### Câu 8: Cổng của service có còn mở ra Internet sau khi đặt Nginx phía trước không? Chứng minh bằng một lệnh.
- **Trả lời:**
  - **Không.** Các cổng của backend service (8081-8084) và database (5432) chỉ mở trong mạng Docker nội bộ (`minimart-net`), không hề được ánh xạ ra ngoài host trong file `docker-compose.prod.yml`, đồng thời tường lửa UFW đã khoá toàn bộ chỉ cho phép cổng 80 và 443.
  - **Lệnh chứng minh từ máy khác:** Dùng lệnh `nmap` hoặc `nc`:
    ```bash
    nmap -p 8080-8084,5432 <IP_MAY_CHU>
    ```
    Kết quả: Toàn bộ các cổng này đều ở trạng thái `filtered` hoặc `closed`, chỉ duy nhất cổng 80 và 443 mở (`open`).

---

### Câu 9: Phân biệt số đo loại đếm luỹ kế (Counter) và loại đo tức thời (Gauge). Mỗi loại cho một ví dụ trong hệ thống của nhóm.
- **Trả lời:**
  - **Counter (Đếm luỹ kế):** Là giá trị số đo chỉ tăng dần theo thời gian (hoặc reset về 0 khi restart ứng dụng). Dùng hàm `rate()` hoặc `increase()` để tính vận tốc thay đổi.
    - *Ví dụ trong MiniMart:* `gateway_http_requests_total` hoặc `http_server_requests_seconds_count` (Tổng số request đã tiếp nhận).
  - **Gauge (Đo tức thời):** Là giá trị số đo có thể tăng hoặc giảm tự do tại bất kỳ thời điểm nào, phản ánh trạng thái hiện tại của hệ thống.
    - *Ví dụ trong MiniMart:* `jvm_memory_used_bytes` (Dung lượng RAM thực tế JVM đang dùng ngay thời điểm này) hoặc `process_cpu_usage`.

---

### Câu 10: Biểu đồ giám sát báo mọi thứ bình thường nhưng khách hàng vẫn mất tiền. Giải thích vì sao điều đó xảy ra được, và công cụ nào phát hiện ra.
- **Trả lời:**
  - **Vì sao xảy ra:**
    - Prometheus và Grafana chỉ đo lường số liệu hạ tầng tổng thể (HTTP RPS, thời gian phản hồi, trạng thái 200 OK, CPU/RAM).
    - Nếu có lỗi logic nghiệp vụ trong chuỗi phân tán (ví dụ: Bước 3 trừ tiền thành công, Bước 4 shipping từ chối nhưng hàm bù trừ Bước 5 bị lỗi không hoàn tiền lại cho khách), thì API vẫn trả về 200 OK, Prometheus vẫn ghi nhận các request thành công và không thấy lỗi 5xx. Do đó trên Dashboard mọi thứ vẫn xanh đẹp nhưng ví khách hàng đã bị mất tiền oan.
  - **Công cụ phát hiện:**
    - **Cụm Log tập trung (EFK - Elasticsearch, Fluentd, Kibana):** Chỉ có log tập trung chi tiết chuẩn ECS lọc theo `trace.id` mới cho phép nhìn thấy dòng log bất thường ở mức `WARN`/`ERROR` hoặc so sánh số dư ví trước và sau giao dịch để phát hiện sai lệch tài chính.
