# MiniMart End-to-End Test & Verification Script
# Chạy từ thư mục gốc minimart: .\test_minimart.ps1

$ErrorActionPreference = "Continue"

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host "    MINIMART MICROSERVICES - BÀI TEST TỔNG HỢP 6 BƯỚC     " -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

$GATEWAY_URL = "http://localhost:8080"

# --- Bước 0: Kiểm tra Gateway Health ---
Write-Host "`n[0/5] Kiểm tra sức khỏe Gateway..." -ForegroundColor Yellow
try {
    $gwHealth = Invoke-RestMethod -Uri "$GATEWAY_URL/health" -Method Get
    Write-Host "  -> Gateway Status: $($gwHealth.status)" -ForegroundColor Green
} catch {
    Write-Host "  -> Gateway chưa sẵn sàng tại $GATEWAY_URL. Hãy đảm bảo docker compose up đã chạy xong!" -ForegroundColor Red
    exit 1
}

# --- Bước 1: Khởi tạo dữ liệu mẫu (Seed Data) ---
Write-Host "`n[1/5] Khởi tạo dữ liệu mẫu (Product & Customer)..." -ForegroundColor Yellow

$productBody = @{
    name = "Laptop Gaming ASUS ROG"
    price = 25000000
    stock = 10
    description = "Core i9, 32GB RAM, RTX 4080"
} | ConvertTo-Json

$cust1Body = @{
    name = "Nguyen Van A"
    email = "nguyenvana@gmail.com"
    address = "123 Tran Hung Dao, District 1, HoChiMinh"
    walletBalance = 100000000
} | ConvertTo-Json

$cust2Body = @{
    name = "Tran Thi B"
    email = "tranthib@gmail.com"
    address = "Thị trấn Trường Sa, Huyện Trường Sa, Khánh Hòa"
    walletBalance = 100000000
} | ConvertTo-Json

$prod = Invoke-RestMethod -Uri "$GATEWAY_URL/api/catalog/products" -Method Post -Body $productBody -ContentType "application/json"
Write-Host "  -> Đã tạo Product ID=$($prod.id) - $($prod.name) - Giá: $($prod.price) - Tồn: $($prod.stock)" -ForegroundColor Green

$cust1 = Invoke-RestMethod -Uri "$GATEWAY_URL/api/customers" -Method Post -Body $cust1Body -ContentType "application/json"
Write-Host "  -> Đã tạo Customer 1 (Trong vùng): ID=$($cust1.id) - Ví: $($cust1.walletBalance) VND" -ForegroundColor Green

$cust2 = Invoke-RestMethod -Uri "$GATEWAY_URL/api/customers" -Method Post -Body $cust2Body -ContentType "application/json"
Write-Host "  -> Đã tạo Customer 2 (Ngoài vùng): ID=$($cust2.id) - Ví: $($cust2.walletBalance) VND" -ForegroundColor Green

# --- Bước 2: Đặt đơn THÀNH CÔNG (CONFIRMED) ---
Write-Host "`n[2/5] Đặt đơn hàng bình thường (Kỳ vọng: CONFIRMED)..." -ForegroundColor Yellow
$traceSuccess = [System.Guid]::NewGuid().ToString()

$orderSuccessBody = @{
    customerId = $cust1.id
    productId = $prod.id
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

$cust1After = Invoke-RestMethod -Uri "$GATEWAY_URL/api/customers/$($cust1.id)" -Method Get
Write-Host "  -> Số dư ví khách hàng 1 sau khi trừ tiền: $($cust1After.walletBalance) VND" -ForegroundColor Green

# --- Bước 3: Đặt đơn BỊ TỪ CHỐI (Kịch bản sự cố ngoài vùng giao - CANCELLED & Hoàn tiền) ---
Write-Host "`n[3/5] Đặt đơn hàng kịch bản từ chối (Kỳ vọng: CANCELLED & Hoàn tiền)..." -ForegroundColor Yellow
$traceReject = [System.Guid]::NewGuid().ToString()

$orderRejectBody = @{
    customerId = $cust2.id
    productId = $prod.id
    quantity = 1
} | ConvertTo-Json

$headersReject = @{
    "X-Trace-Id" = $traceReject
}

$cust2Before = Invoke-RestMethod -Uri "$GATEWAY_URL/api/customers/$($cust2.id)" -Method Get
Write-Host "  -> Số dư ví ban đầu khách hàng 2: $($cust2Before.walletBalance) VND" -ForegroundColor Gray

$orderRes2 = Invoke-RestMethod -Uri "$GATEWAY_URL/api/orders" -Method Post -Body $orderRejectBody -ContentType "application/json" -Headers $headersReject
Write-Host "  -> Trace ID: $traceReject" -ForegroundColor Cyan
Write-Host "  -> Order ID: $($orderRes2.id)" -ForegroundColor Red
Write-Host "  -> Trạng thái đơn: $($orderRes2.status)" -ForegroundColor Red
Write-Host "  -> Lý do huỷ: $($orderRes2.cancelReason)" -ForegroundColor Yellow

$cust2After = Invoke-RestMethod -Uri "$GATEWAY_URL/api/customers/$($cust2.id)" -Method Get
Write-Host "  -> Số dư ví sau khi bồi hoàn tự động: $($cust2After.walletBalance) VND" -ForegroundColor Green

if ($cust2Before.walletBalance -eq $cust2After.walletBalance) {
    Write-Host "  [OK] Số dư ví được bảo toàn 100%! Luồng bù trừ hoàn tiền hoạt động hoàn hảo." -ForegroundColor Green
} else {
    Write-Host "  [FAIL] Số dư ví bị sai lệch!" -ForegroundColor Red
}

# --- Bước 4: Thử nghiệm bật/tắt thủ công Reject-Mode qua API ---
Write-Host "`n[4/5] Kiểm tra tính năng bật/tắt Reject-Mode có kiểm soát của shipping-service..." -ForegroundColor Yellow
$toggleOn = Invoke-RestMethod -Uri "$GATEWAY_URL/api/shipping/reject-mode?enabled=true" -Method Put
Write-Host "  -> Đã bật reject-mode: $($toggleOn.message)" -ForegroundColor Magenta

# Đặt thử với khách hàng 1 (vốn trong vùng) nhưng lúc này reject-mode đang bật
$traceRejectManual = [System.Guid]::NewGuid().ToString()
$orderRes3 = Invoke-RestMethod -Uri "$GATEWAY_URL/api/orders" -Method Post -Body $orderSuccessBody -ContentType "application/json" -Headers @{ "X-Trace-Id" = $traceRejectManual }
Write-Host "  -> Đặt đơn khi reject-mode=ON -> Kết quả: $($orderRes3.status), Lý do: $($orderRes3.cancelReason)" -ForegroundColor Yellow

# Tắt lại reject-mode
$toggleOff = Invoke-RestMethod -Uri "$GATEWAY_URL/api/shipping/reject-mode?enabled=false" -Method Put
Write-Host "  -> Đã tắt reject-mode: $($toggleOff.message)" -ForegroundColor Green

# --- Bước 5: Kiểm tra Metrics Actuator Prometheus ---
Write-Host "`n[5/5] Kiểm tra Prometheus metrics từ Gateway & Services..." -ForegroundColor Yellow
$metrics = Invoke-WebRequest -Uri "$GATEWAY_URL/actuator/prometheus" -Method Get
if ($metrics.Content -match "gateway_http_requests_total") {
    Write-Host "  [OK] Endpoint /actuator/prometheus đang xuất số đo chuẩn Prometheus!" -ForegroundColor Green
}

Write-Host "`n==========================================================" -ForegroundColor Cyan
Write-Host "    TOÀN BỘ BÀI TEST NGHIỆP VỤ & SỰ CỐ ĐÃ HOÀN TẤT!      " -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan
