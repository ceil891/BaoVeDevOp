#!/bin/bash
# ==============================================================================
# MiniMart PostgreSQL Automated Backup Script
# Creates compressed full cluster backup with timestamp
# ==============================================================================

set -e

BACKUP_DIR="/var/backups/minimart"
TIMESTAMP=$(date +"%Y%m%d_%H%M%S")
BACKUP_FILE="${BACKUP_DIR}/minimart_backup_${TIMESTAMP}.sql.gz"
RETENTION_DAYS=7

mkdir -p "${BACKUP_DIR}"

echo "[INFO] Starting MiniMart database backup at $(date)..."

# Thực hiện pg_dumpall từ container minimart-postgres và nén bằng gzip
docker exec minimart-postgres pg_dumpall -U minimart | gzip > "${BACKUP_FILE}"

echo "[SUCCESS] Backup completed successfully: ${BACKUP_FILE}"
echo "[INFO] Backup size: $(du -h "${BACKUP_FILE}" | cut -f1)"

# Tự động dọn dẹp các bản backup cũ hơn 7 ngày (Retention Policy)
echo "[INFO] Cleaning up backups older than ${RETENTION_DAYS} days..."
find "${BACKUP_DIR}" -name "minimart_backup_*.sql.gz" -type f -mtime +${RETENTION_DAYS} -delete

echo "[SUCCESS] Backup and cleanup job completed."
