# MiniMart Database Restore Script for Windows / PowerShell
param (
    [Parameter(Mandatory=$true)]
    [string]$BackupFile
)

$ErrorActionPreference = "Stop"

if (-not (Test-Path $BackupFile)) {
    Write-Host "[ERROR] Không tìm thấy file backup: $BackupFile" -ForegroundColor Red
    exit 1
}

Write-Host "[WARNING] Chuẩn bị khôi phục cơ sở dữ liệu từ: $BackupFile" -ForegroundColor Yellow
$confirm = Read-Host "Bạn có chắc chắn muốn ghi đè dữ liệu hiện tại không? (Y/N)"
if ($confirm -ne 'Y' -and $confirm -ne 'y') {
    Write-Host "[INFO] Đã huỷ thao tác khôi phục." -ForegroundColor Gray
    exit 0
}

Write-Host "[INFO] Đang nạp dữ liệu vào container minimart-postgres..." -ForegroundColor Cyan
Get-Content $BackupFile | docker exec -i minimart-postgres psql -U minimart -d postgres

Write-Host "[SUCCESS] Khôi phục cơ sở dữ liệu thành công!" -ForegroundColor Green
