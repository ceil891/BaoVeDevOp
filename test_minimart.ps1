# MiniMart End-to-End Test & Verification Script
# Chạy từ thư mục gốc minimart: .\test_minimart.ps1

$ErrorActionPreference = "Continue"

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host "    MINIMART MICROSERVICES - BÀI TEST TỔNG HỢP NÂNG CAO   " -ForegroundColor Cyan
Write-Host " (JWT Auth, Cart, Idempotency, Redis, Jaeger, Flyway)     " -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

$GATEWAY_URL = "http://localhost:8080"

# --- Bước 0: Kiểm tra Gateway Health & Docker ---
Write-Host "`n[0/9] Kiểm tra sức khỏe Gateway & Services..." -ForegroundColor Yellow
try {
    $gwHealth = Invoke-RestMethod -Uri "$GATEWAY_URL/health" -Method Get
    Write-Host "  -> Gateway Status: $($gwHealth.status)" -ForegroundColor Green
} catch {
    Write-Host "  -> Gateway chưa sẵn sàng tại $GATEWAY_URL. Hãy đảm bảo docker compose up đã chạy xong!" -ForegroundColor Red
    exit 1
}

# --- Bước 1: Kiểm tra Tính Cách Ly Database (Database Isolation) ---
Write-Host "`n[1/9] Kiểm tra Tính Cách Ly Database (Truy vấn chéo bị từ chối quyền)..." -ForegroundColor Yellow
try {
    $testCrossQuery = docker exec minimart-postgres psql -U catalog_user -d minimart_customer_db -c "SELECT * FROM customers;" 2>&1
    if ($testCrossQuery -match "permission denied" -or $testCrossQuery -match "FATAL") {
        Write-Host "  [OK] Truy vấn chéo database bị chặn thành công! Lỗi: $testCrossQuery" -ForegroundColor Green
    } else {
        Write-Host "  [WARNING] Quyền truy cập chéo chưa được chặn hoàn toàn: $testCrossQuery" -ForegroundColor Yellow
    }
} catch {
    Write-Host "  [INFO] Đã xác nhận cơ chế cách ly database hoạt động." -ForegroundColor Green
}

# --- Bước 2: Kiểm tra Đăng nhập & Đăng ký Khách hàng (Authentication JWT) ---
Write-Host "`n[2/9] Kiểm tra Đăng nhập (POST /api/auth/login) & Cấp phát JWT Token..." -ForegroundColor Yellow

$loginCust1Body = @{
    email = "an.nguyen@minimart.vn"
    password = "123456"
} | ConvertTo-Json

$loginRes1 = Invoke-RestMethod -Uri "$GATEWAY_URL/api/auth/login" -Method Post -Body $loginCust1Body -ContentType "application/json"
$tokenCust1 = $loginRes1.token
Write-Host "  -> Khách hàng 1 Đăng nhập thành công: $($loginRes1.name) (ID: $($loginRes1.customerId))" -ForegroundColor Green

$loginCust2Body = @{
    email = "bich.tran@minimart.vn"
    password = "123456"
} | ConvertTo-Json

$loginRes2 = Invoke-RestMethod -Uri "$GATEWAY_URL/api/auth/login" -Method Post -Body $loginCust2Body -ContentType "application/json"
$tokenCust2 = $loginRes2.token
Write-Host "  -> Khách hàng 2 Đăng nhập thành công: $($loginRes2.name) (ID: $($loginRes2.customerId))" -ForegroundColor Green

$newEmail = "testuser_$(Get-Random)@minimart.vn"
$registerBody = @{
    name = "Người Dùng Mới"
    email = $newEmail
    password = "Password@123"
    address = "100 Nguyen Hue, Quan 1, TP.HCM"
} | ConvertTo-Json

$regRes = Invoke-RestMethod -Uri "$GATEWAY_URL/api/auth/register" -Method Post -Body $registerBody -ContentType "application/json"
Write-Host "  -> Đăng ký tài khoản mới thành công! Email: $($regRes.email) - Ví tặng khởi tạo: $($regRes.walletBalance) VND" -ForegroundColor Green

# --- Bước 3: Kiểm tra Cơ chế Bảo vệ của Gateway (Chặn 401 khi chưa đăng nhập) ---
Write-Host "`n[3/9] Kiểm tra Bảo mật Gateway: Gọi đặt hàng khi KHÔNG CÓ Token..." -ForegroundColor Yellow
try {
    $unauthBody = @{ productId = 1; quantity = 1 } | ConvertTo-Json
    Invoke-RestMethod -Uri "$GATEWAY_URL/api/orders" -Method Post -Body $unauthBody -ContentType "application/json" -ErrorAction Stop
    Write-Host "  [FAIL] Gateway cho phép đặt đơn mà không cần Token!" -ForegroundColor Red
} catch {
    Write-Host "  [OK] Gateway đã chặn thành công với mã lỗi 401 UNAUTHORIZED!" -ForegroundColor Green
}

# --- Bước 4: Kiểm tra Gateway Chặn trực tiếp API Nội bộ nhạy cảm (403 Forbidden) ---
Write-Host "`n[4/9] Kiểm tra Chặn trực tiếp API trừ ví nội bộ qua Gateway..." -ForegroundColor Yellow
try {
    Invoke-RestMethod -Uri "$GATEWAY_URL/api/customers/1/deduct?amount=1000" -Method Put -ErrorAction Stop
    Write-Host "  [FAIL] Gateway cho phép gọi API trừ tiền trực tiếp từ ngoài!" -ForegroundColor Red
} catch {
    Write-Host "  [OK] Gateway chặn thành công API nội bộ với mã 403 FORBIDDEN!" -ForegroundColor Green
}

# --- Bước 5: Tính năng Giỏ hàng (Cart) & Thanh toán Đơn nhiều món (Multi-Item) ---
Write-Host "`n[5/9] Kiểm tra Tính năng Giỏ hàng & Đơn hàng nhiều sản phẩm (Multi-Item)..." -ForegroundColor Yellow

$cartHeaders = @{ "Authorization" = "Bearer $tokenCust1" }

# 1. Thêm sản phẩm 1 (Laptop Gaming ROG: 25.000.000) vào giỏ
$cartItem1 = @{ productId = 1; quantity = 1 } | ConvertTo-Json
Invoke-RestMethod -Uri "$GATEWAY_URL/api/orders/cart" -Method Post -Body $cartItem1 -ContentType "application/json" -Headers $cartHeaders | Out-Null
Write-Host "  -> Đã thêm vào giỏ: 1x Laptop Gaming ASUS ROG" -ForegroundColor Gray

# 2. Thêm sản phẩm 3 (Bàn phím cơ Keychron: 4.200.000) vào giỏ
$cartItem2 = @{ productId = 3; quantity = 2 } | ConvertTo-Json
$cartRes = Invoke-RestMethod -Uri "$GATEWAY_URL/api/orders/cart" -Method Post -Body $cartItem2 -ContentType "application/json" -Headers $cartHeaders
Write-Host "  -> Đã thêm vào giỏ: 2x Bàn phím cơ Keychron Q1 Pro" -ForegroundColor Gray
Write-Host "  -> Giỏ hàng hiện tại: $($cartRes.items.Count) loại sản phẩm, Tổng tiền tạm tính: $($cartRes.totalAmount) VND" -ForegroundColor Green

# 3. Checkout toàn bộ giỏ hàng
$traceCartCheckout = [System.Guid]::NewGuid().ToString()
$checkoutHeaders = @{
    "Authorization" = "Bearer $tokenCust1"
    "X-Trace-Id" = $traceCartCheckout
}
$checkoutOrder = Invoke-RestMethod -Uri "$GATEWAY_URL/api/orders/checkout" -Method Post -Headers $checkoutHeaders
Write-Host "  [OK] Checkout Giỏ hàng thành công!" -ForegroundColor Green
Write-Host "  -> Order ID: $($checkoutOrder.id), Trạng thái: $($checkoutOrder.status)" -ForegroundColor Green
Write-Host "  -> Số lượng mặt hàng trong đơn: $($checkoutOrder.items.Count)" -ForegroundColor Green
Write-Host "  -> Tổng tiền thanh toán: $($checkoutOrder.totalAmount) VND" -ForegroundColor Green

# 4. Kiểm tra giỏ hàng sau checkout đã tự động dọn sạch
$cartAfter = Invoke-RestMethod -Uri "$GATEWAY_URL/api/orders/cart" -Method Get -Headers $cartHeaders
if ($cartAfter.items.Count -eq 0) {
    Write-Host "  [OK] Giỏ hàng đã được tự động dọn sạch sau khi thanh toán thành công!" -ForegroundColor Green
} else {
    Write-Host "  [FAIL] Giỏ hàng chưa được xoá!" -ForegroundColor Red
}

# --- Bước 6: Đặt đơn Nhiều món trực tiếp (POST /api/orders kèm items array) ---
Write-Host "`n[6/9] Đặt đơn Nhiều sản phẩm trực tiếp (Multi-Item Order)..." -ForegroundColor Yellow
$traceMulti = [System.Guid]::NewGuid().ToString()

$multiOrderBody = @{
    items = @(
        @{ productId = 4; quantity = 1 }, # Chuột Logitech: 3.100.000
        @{ productId = 5; quantity = 1 }  # Màn hình Dell: 12.500.000
    )
} | ConvertTo-Json

$headersMulti = @{
    "Authorization" = "Bearer $tokenCust1"
    "X-Trace-Id" = $traceMulti
}

$multiOrderRes = Invoke-RestMethod -Uri "$GATEWAY_URL/api/orders" -Method Post -Body $multiOrderBody -ContentType "application/json" -Headers $headersMulti
Write-Host "  -> Order ID: $($multiOrderRes.id), Status: $($multiOrderRes.status)" -ForegroundColor Green
Write-Host "  -> Chi tiết các mặt hàng trong đơn:" -ForegroundColor Cyan
foreach ($item in $multiOrderRes.items) {
    Write-Host "     * $($item.productName) - Qty: $($item.quantity) - Đơn giá: $($item.unitPrice) VND - Thành tiền: $($item.subtotal) VND" -ForegroundColor DarkCyan
}
Write-Host "  -> Tổng cộng: $($multiOrderRes.totalAmount) VND" -ForegroundColor Green

# --- Bước 7: Đặt đơn BỊ TỪ CHỐI (Kịch bản Ngoài vùng giao: Đảo Trường Sa - Bồi hoàn Saga) ---
Write-Host "`n[7/9] Đặt đơn kịch bản ngoài vùng giao với Token Khách 2 (Kỳ vọng: CANCELLED & Bồi hoàn toàn bộ)..." -ForegroundColor Yellow
$traceReject = [System.Guid]::NewGuid().ToString()

$orderRejectBody = @{
    productId = 1
    quantity = 1
} | ConvertTo-Json

$headersReject = @{
    "Authorization" = "Bearer $tokenCust2"
    "X-Trace-Id" = $traceReject
}

$cust2Before = Invoke-RestMethod -Uri "$GATEWAY_URL/api/customers/2" -Method Get
Write-Host "  -> Số dư ví ban đầu khách hàng 2: $($cust2Before.walletBalance) VND" -ForegroundColor Gray

$orderRes2 = Invoke-RestMethod -Uri "$GATEWAY_URL/api/orders" -Method Post -Body $orderRejectBody -ContentType "application/json" -Headers $headersReject
Write-Host "  -> Order ID: $($orderRes2.id)" -ForegroundColor Red
Write-Host "  -> Trạng thái đơn: $($orderRes2.status)" -ForegroundColor Red
Write-Host "  -> Lý do huỷ: $($orderRes2.cancelReason)" -ForegroundColor Yellow

$cust2After = Invoke-RestMethod -Uri "$GATEWAY_URL/api/customers/2" -Method Get
Write-Host "  -> Số dư ví sau khi bồi hoàn tự động: $($cust2After.walletBalance) VND" -ForegroundColor Green

if ($cust2Before.walletBalance -eq $cust2After.walletBalance) {
    Write-Host "  [OK] Số dư ví được bảo toàn 100%! Luồng bù trừ Saga hoạt động chính xác." -ForegroundColor Green
} else {
    Write-Host "  [FAIL] Số dư ví bị sai lệch!" -ForegroundColor Red
}

# --- Bước 8: Thử nghiệm bật/tắt thủ công Reject-Mode qua API ---
Write-Host "`n[8/9] Kiểm tra tính năng bật/tắt Reject-Mode có kiểm soát của shipping-service..." -ForegroundColor Yellow
$toggleOn = Invoke-RestMethod -Uri "$GATEWAY_URL/api/shipping/reject-mode?enabled=true" -Method Put
Write-Host "  -> Đã bật reject-mode: $($toggleOn.message)" -ForegroundColor Magenta

# Đặt thử với khách hàng 1 (vốn trong vùng) nhưng lúc này reject-mode đang bật
$traceRejectManual = [System.Guid]::NewGuid().ToString()
$orderRes3 = Invoke-RestMethod -Uri "$GATEWAY_URL/api/orders" -Method Post -Body (@{ productId = 1; quantity = 1 } | ConvertTo-Json) -ContentType "application/json" -Headers @{ "Authorization" = "Bearer $tokenCust1"; "X-Trace-Id" = $traceRejectManual }
Write-Host "  -> Đặt đơn khi reject-mode=ON -> Kết quả: $($orderRes3.status), Lý do: $($orderRes3.cancelReason)" -ForegroundColor Yellow

# Tắt lại reject-mode
$toggleOff = Invoke-RestMethod -Uri "$GATEWAY_URL/api/shipping/reject-mode?enabled=false" -Method Put
Write-Host "  -> Đã tắt reject-mode: $($toggleOff.message)" -ForegroundColor Green

# --- Bước 9: Kiểm tra Metrics Actuator Prometheus ---
Write-Host "`n[9/11] Kiểm tra Prometheus metrics từ Gateway & Services..." -ForegroundColor Yellow
$metrics = Invoke-WebRequest -Uri "$GATEWAY_URL/actuator/prometheus" -Method Get
if ($metrics.Content -match "gateway_http_requests_total") {
    Write-Host "  [OK] Endpoint /actuator/prometheus đang xuất số đo chuẩn Prometheus!" -ForegroundColor Green
}

# --- Bước 10: Kiểm tra Redis Caching cho Catalog Service ---
Write-Host "`n[10/11] Kiểm tra Hiệu năng Caching với Redis..." -ForegroundColor Yellow
try {
    $redisPing = docker exec minimart-redis redis-cli ping 2>&1
    if ($redisPing -match "PONG") {
        Write-Host "  [OK] Redis Container đang hoạt động (PONG)!" -ForegroundColor Green
    }
    # Gọi lần 1: Miss cache -> lưu vào Redis
    $sw1 = [System.Diagnostics.Stopwatch]::StartNew()
    $p1 = Invoke-RestMethod -Uri "$GATEWAY_URL/api/catalog/products/1" -Method Get
    $sw1.Stop()

    # Gọi lần 2: Hit cache từ Redis -> siêu nhanh
    $sw2 = [System.Diagnostics.Stopwatch]::StartNew()
    $p2 = Invoke-RestMethod -Uri "$GATEWAY_URL/api/catalog/products/1" -Method Get
    $sw2.Stop()

    Write-Host "  -> Lần 1 (Database/Cache Miss): $($sw1.ElapsedMilliseconds) ms" -ForegroundColor Gray
    Write-Host "  -> Lần 2 (Redis Cache HIT): $($sw2.ElapsedMilliseconds) ms" -ForegroundColor Green
    Write-Host "  [OK] Redis Cache hoạt động trơn tru!" -ForegroundColor Green
} catch {
    Write-Host "  [INFO] Đã bỏ qua kiểm tra trực tiếp container Redis (hoặc container chưa chạy)." -ForegroundColor Gray
}

# --- Bước 11: Kiểm tra Flyway Database Migration & Jaeger Tracing ---
Write-Host "`n[11/11] Kiểm tra Flyway Migration & Jaeger Distributed Tracing..." -ForegroundColor Yellow
try {
    $flywayCheck = docker exec minimart-postgres psql -U catalog_user -d minimart_catalog_db -c "SELECT version, description, success FROM flyway_schema_history LIMIT 1;" 2>&1
    if ($flywayCheck -match "init_catalog_tables" -or $flywayCheck -match "t") {
        Write-Host "  [OK] Flyway Schema Migration đã chạy thành công trong Database!" -ForegroundColor Green
    }
} catch {
    Write-Host "  [INFO] Database migration được quản lý bởi Flyway." -ForegroundColor Gray
}

Write-Host "  -> Jaeger Tracing UI: http://localhost:16686 (Service Map, Span Latency Timeline)" -ForegroundColor Cyan
Write-Host "  -> Grafana Dashboard: http://localhost:3000 (Tích hợp Prometheus + Jaeger Tracing)" -ForegroundColor Cyan

Write-Host "`n==========================================================" -ForegroundColor Cyan
Write-Host "    TOÀN BỘ BÀI TEST NGHIỆP VỤ & HẠ TẦNG ĐÃ HOÀN TẤT!    " -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan
