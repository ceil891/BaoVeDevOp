# MiniMart Database Backup Script for Windows / PowerShell
param (
    [string]$BackupDir = "d:\BaiS5CuoiKy\minimart\backups"
)

$ErrorActionPreference = "Stop"

if (-not (Test-Path $BackupDir)) {
    New-Item -ItemType Directory -Path $BackupDir -Force | Out-Null
}

$timestamp = Get-Date -Format "yyyyMMdd_HHmmss"
$backupFile = Join-Path $BackupDir "minimart_backup_$timestamp.sql"

Write-Host "[INFO] Bắt đầu sao lưu toàn bộ PostgreSQL Cluster..." -ForegroundColor Cyan
docker exec minimart-postgres pg_dumpall -U minimart > $backupFile

if (Test-Path $backupFile) {
    $size = (Get-Item $backupFile).Length / 1MB
    Write-Host "[SUCCESS] Sao lưu thành công: $backupFile ($([math]::Round($size, 2)) MB)" -ForegroundColor Green
} else {
    Write-Host "[FAIL] Sao lưu thất bại!" -ForegroundColor Red
}
