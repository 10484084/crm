#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 1 ]]; then
  printf '用法: CONFIRM_RESTORE=YES %s <备份文件.sql.gz>\n' "$0" >&2
  exit 2
fi
if [[ "${CONFIRM_RESTORE:-}" != "YES" ]]; then
  printf '恢复会覆盖同名数据表；确认后设置 CONFIRM_RESTORE=YES。\n' >&2
  exit 2
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BACKUP_FILE="$(realpath "$1")"
if [[ ! -f "${BACKUP_FILE}" ]]; then
  printf '备份文件不存在: %s\n' "${BACKUP_FILE}" >&2
  exit 2
fi
gzip -t "${BACKUP_FILE}"

cd "${SCRIPT_DIR}"
gzip -dc "${BACKUP_FILE}" | docker compose exec -T mysql sh -c '
  export MYSQL_PWD="$MYSQL_ROOT_PASSWORD"
  exec mysql --user=root
'
printf '数据库恢复完成: %s\n' "${BACKUP_FILE}"
