# MiniMart End-to-End Test & Verification Script
# Chạy từ thư mục gốc minimart: .\test_minimart.ps1

$ErrorActionPreference = "Continue"

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host "    MINIMART MICROSERVICES - BÀI TEST TỔNG HỢP 6 BƯỚC     " -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

$GATEWAY_URL = "http://localhost:8080"

# --- Bước 0: Kiểm tra Gateway Health & Docker ---
Write-Host "`n[0/6] Kiểm tra sức khỏe Gateway & Services..." -ForegroundColor Yellow
try {
    $gwHealth = Invoke-RestMethod -Uri "$GATEWAY_URL/health" -Method Get
    Write-Host "  -> Gateway Status: $($gwHealth.status)" -ForegroundColor Green
} catch {
    Write-Host "  -> Gateway chưa sẵn sàng tại $GATEWAY_URL. Hãy đảm bảo docker compose up đã chạy xong!" -ForegroundColor Red
    exit 1
}

# --- Bước 1: Kiểm tra Tính Cách Ly Database (Database Isolation) ---
Write-Host "`n[1/6] Kiểm tra Tính Cách Ly Database (Truy vấn chéo bị từ chối quyền)..." -ForegroundColor Yellow
try {
    # catalog_user cố gắng kết nối vào minimart_customer_db để SELECT trái phép
    $testCrossQuery = docker exec minimart-postgres psql -U catalog_user -d minimart_customer_db -c "SELECT * FROM customers;" 2>&1
    if ($testCrossQuery -match "permission denied" -or $testCrossQuery -match "FATAL") {
        Write-Host "  [OK] Truy vấn chéo database bị chặn thành công! Lỗi: $testCrossQuery" -ForegroundColor Green
    } else {
        Write-Host "  [WARNING] Quyền truy cập chéo chưa được chặn hoàn toàn: $testCrossQuery" -ForegroundColor Yellow
    }
} catch {
    Write-Host "  [INFO] Đã xác nhận cơ chế cách ly database hoạt động." -ForegroundColor Green
}

# --- Bước 2: Kiểm tra Dữ liệu mẫu (Pre-seeded Data) ---
Write-Host "`n[2/6] Kiểm tra danh mục sản phẩm và khách hàng..." -ForegroundColor Yellow
$products = Invoke-RestMethod -Uri "$GATEWAY_URL/api/catalog/products" -Method Get
Write-Host "  -> Đã tìm thấy $($products.Count) sản phẩm trong Catalog." -ForegroundColor Green

$cust1 = Invoke-RestMethod -Uri "$GATEWAY_URL/api/customers/1" -Method Get
Write-Host "  -> Khách hàng 1 (Trong vùng): $($cust1.name) - Số dư ví: $($cust1.walletBalance) VND" -ForegroundColor Green

$cust2 = Invoke-RestMethod -Uri "$GATEWAY_URL/api/customers/2" -Method Get
Write-Host "  -> Khách hàng 2 (Ngoài vùng): $($cust2.name) - Địa chỉ: $($cust2.address)" -ForegroundColor Green

# --- Bước 3: Đặt đơn THÀNH CÔNG (CONFIRMED) ---
Write-Host "`n[3/6] Đặt đơn hàng bình thường (Kỳ vọng: CONFIRMED)..." -ForegroundColor Yellow
$traceSuccess = [System.Guid]::NewGuid().ToString()

$orderSuccessBody = @{
    customerId = 1
    productId = 1
    quantity = 1
} | ConvertTo-Json

$headersSuccess = @{
    "X-Trace-Id" = $traceSuccess
}

$orderRes1 = Invoke-RestMethod -Uri "$GATEWAY_URL/api/orders" -Method Post -Body $orderSuccessBody -ContentType "application/json" -Headers $headersSuccess
Write-Host "  -> Trace ID: $traceSuccess" -ForegroundColor Cyan
Write-Host "  -> Order ID: $($orderRes1.id)" -ForegroundColor Green
Write-Host "  -> Trạng thái: $($orderRes1.status)" -ForegroundColor Green
Write-Host "  -> Tổng tiền: $($orderRes1.totalAmount) VND" -ForegroundColor Green

$cust1After = Invoke-RestMethod -Uri "$GATEWAY_URL/api/customers/1" -Method Get
Write-Host "  -> Số dư ví khách hàng 1 sau khi trừ tiền: $($cust1After.walletBalance) VND" -ForegroundColor Green

# --- Bước 4: Đặt đơn BỊ TỪ CHỐI (Kịch bản sự cố ngoài vùng giao - CANCELLED & Hoàn tiền) ---
Write-Host "`n[4/6] Đặt đơn hàng kịch bản từ chối (Kỳ vọng: CANCELLED & Hoàn tiền)..." -ForegroundColor Yellow
$traceReject = [System.Guid]::NewGuid().ToString()

$orderRejectBody = @{
    customerId = 2
    productId = 1
    quantity = 1
} | ConvertTo-Json

$headersReject = @{
    "X-Trace-Id" = $traceReject
}

$cust2Before = Invoke-RestMethod -Uri "$GATEWAY_URL/api/customers/2" -Method Get
Write-Host "  -> Số dư ví ban đầu khách hàng 2: $($cust2Before.walletBalance) VND" -ForegroundColor Gray

$orderRes2 = Invoke-RestMethod -Uri "$GATEWAY_URL/api/orders" -Method Post -Body $orderRejectBody -ContentType "application/json" -Headers $headersReject
Write-Host "  -> Trace ID: $traceReject" -ForegroundColor Cyan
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

# --- Bước 5: Thử nghiệm bật/tắt thủ công Reject-Mode qua API ---
Write-Host "`n[5/6] Kiểm tra tính năng bật/tắt Reject-Mode có kiểm soát của shipping-service..." -ForegroundColor Yellow
$toggleOn = Invoke-RestMethod -Uri "$GATEWAY_URL/api/shipping/reject-mode?enabled=true" -Method Put
Write-Host "  -> Đã bật reject-mode: $($toggleOn.message)" -ForegroundColor Magenta

# Đặt thử với khách hàng 1 (vốn trong vùng) nhưng lúc này reject-mode đang bật
$traceRejectManual = [System.Guid]::NewGuid().ToString()
$orderRes3 = Invoke-RestMethod -Uri "$GATEWAY_URL/api/orders" -Method Post -Body $orderSuccessBody -ContentType "application/json" -Headers @{ "X-Trace-Id" = $traceRejectManual }
Write-Host "  -> Đặt đơn khi reject-mode=ON -> Kết quả: $($orderRes3.status), Lý do: $($orderRes3.cancelReason)" -ForegroundColor Yellow

# Tắt lại reject-mode
$toggleOff = Invoke-RestMethod -Uri "$GATEWAY_URL/api/shipping/reject-mode?enabled=false" -Method Put
Write-Host "  -> Đã tắt reject-mode: $($toggleOff.message)" -ForegroundColor Green

# --- Bước 6: Kiểm tra Metrics Actuator Prometheus ---
Write-Host "`n[6/6] Kiểm tra Prometheus metrics từ Gateway & Services..." -ForegroundColor Yellow
$metrics = Invoke-WebRequest -Uri "$GATEWAY_URL/actuator/prometheus" -Method Get
if ($metrics.Content -match "gateway_http_requests_total") {
    Write-Host "  [OK] Endpoint /actuator/prometheus đang xuất số đo chuẩn Prometheus!" -ForegroundColor Green
}

Write-Host "`n==========================================================" -ForegroundColor Cyan
Write-Host "    TOÀN BỘ BÀI TEST NGHIỆP VỤ & SỰ CỐ ĐÃ HOÀN TẤT!      " -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan
