#!/bin/bash
# ==============================================================================
# MiniMart PostgreSQL Database Restore Script
# Restores cluster from a specified compressed backup file
# Usage: ./restore.sh /path/to/backup.sql.gz
# ==============================================================================

set -e

if [ -z "$1" ]; then
    echo "[ERROR] Please provide the backup file path to restore."
    echo "Usage: $0 /var/backups/minimart/minimart_backup_YYYYMMDD_HHMMSS.sql.gz"
    exit 1
fi

BACKUP_FILE="$1"

if [ ! -f "${BACKUP_FILE}" ]; then
    echo "[ERROR] File not found: ${BACKUP_FILE}"
    exit 1
fi

echo "[WARNING] You are about to restore the database from: ${BACKUP_FILE}"
echo "[WARNING] This will overwrite current database state!"
read -p "Are you sure you want to proceed? (y/N): " -r
if [[ ! $REPLY =~ ^[Yy]$ ]]; then
    echo "[INFO] Restore operation cancelled."
    exit 0
fi

echo "[INFO] Restoring database to container minimart-postgres..."

gunzip -c "${BACKUP_FILE}" | docker exec -i minimart-postgres psql -U minimart -d postgres

echo "[SUCCESS] Database restoration completed successfully!"
