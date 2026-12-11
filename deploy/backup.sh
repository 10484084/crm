#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BACKUP_DIR="${BACKUP_DIR:-${SCRIPT_DIR}/backups}"
STAMP="$(date +%Y%m%d-%H%M%S)"
TARGET="${BACKUP_DIR}/anfu-crm-${STAMP}.sql.gz"
TEMP="${TARGET}.tmp"

mkdir -p "${BACKUP_DIR}"
cd "${SCRIPT_DIR}"
docker compose exec -T mysql sh -c '
  export MYSQL_PWD="$MYSQL_ROOT_PASSWORD"
  exec mysqldump --user=root --single-transaction --routines --triggers --hex-blob \
    --set-gtid-purged=OFF --databases "$MYSQL_DATABASE"
' | gzip > "${TEMP}"
gzip -t "${TEMP}"
mv "${TEMP}" "${TARGET}"
sha256sum "${TARGET}" > "${TARGET}.sha256"
printf '%s\n' "${TARGET}"
