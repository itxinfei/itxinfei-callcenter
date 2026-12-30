#!/usr/bin/env bash
# =============================================================================
# itxinfei-callcenter 全量备份（MySQL）
#
# 对应 docs/74 §5.1（O3 备份策略）：mysqldump 全备 + 异机存放 + 保留期清理 + 校验。
# 只读操作，不修改任何业务数据。
#
# 用法：
#   MYSQL_PASSWORD=xxx bash backup-mysql.sh
#   MYSQL_PASSWORD=xxx REMOTE_HOST=itxinfei@192.168.20.99 bash backup-mysql.sh
#   MYSQL_PASSWORD=xxx bash backup-mysql.sh --dry-run
#
# 环境变量：
#   BACKUP_MYSQL_HOST / BACKUP_MYSQL_PORT / BACKUP_MYSQL_USER / BACKUP_MYSQL_PASSWORD
#       连接参数（推荐带 BACKUP_ 前缀，避免与业务连接混用；也兼容无前缀写法）。
#       PASSWORD 无默认值，必须由环境变量或 .env 注入（不回显在命令行）。
#   DB_LIST             空格分隔的库名，默认「主库 + 话单库」
#   BACKUP_DIR          本地存放目录，默认脚本所在目录
#   BACKUP_REMOTE_HOST  异机目标 user@host，留空则只存本地
#   BACKUP_REMOTE_DIR   远端目录，默认当前目录
#   BACKUP_KEEP_DAYS    保留天数，默认 14（按文件 mtime 清理本地与异机）
#   COMPRESS            gzip（默认）或 none
# =============================================================================
set -euo pipefail

MYSQL_HOST="${BACKUP_MYSQL_HOST:-${MYSQL_HOST:-127.0.0.1}}"
MYSQL_PORT="${BACKUP_MYSQL_PORT:-${MYSQL_PORT:-3306}}"
MYSQL_USER="${BACKUP_MYSQL_USER:-${MYSQL_USER:-root}}"
MYSQL_PASSWORD="${BACKUP_MYSQL_PASSWORD:-${MYSQL_PASSWORD:-}}"
[ -n "$MYSQL_PASSWORD" ] || { echo "need BACKUP_MYSQL_PASSWORD（或 MYSQL_PASSWORD）" >&2; exit 2; }
DB_LIST="${DB_LIST:-itxinfei_callcenter itxinfei_callcenter_asterisk}"
BACKUP_DIR="${BACKUP_DIR:-$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)}"
REMOTE_HOST="${BACKUP_REMOTE_HOST:-${REMOTE_HOST:-}}"
REMOTE_DIR="${BACKUP_REMOTE_DIR:-${REMOTE_DIR:-.}}"
KEEP_DAYS="${BACKUP_KEEP_DAYS:-${KEEP_DAYS:-14}}"
COMPRESS="${COMPRESS:-gzip}"

DRY_RUN=0
if [ "${1:-}" = "--dry-run" ]; then
  DRY_RUN=1
fi

say() { echo "[$(date '+%F %T')] $*"; }

for bin in mysqldump mysql; do
  command -v "$bin" >/dev/null 2>&1 || { echo "缺少 $bin，请先安装 MySQL 客户端" >&2; exit 1; }
done

STAMP="$(date '+%Y%m%d_%H%M%S')"
OUT_DIR="${BACKUP_DIR}/mysql-${STAMP}"
PREFIX=""

run_sql() {
  # 密码走 MYSQL_PWD，避免出现在进程列表
  MYSQL_PWD="$MYSQL_PASSWORD" mysql -h"$MYSQL_HOST" -P"$MYSQL_PORT" -u"$MYSQL_USER" \
    --default-character-set=utf8mb4 -N -B -e "$1" 2>/dev/null
}

if [ "$DRY_RUN" != "1" ]; then
  if ! MYSQL_PWD="$MYSQL_PASSWORD" mysqladmin -h"$MYSQL_HOST" -P"$MYSQL_PORT" -u"$MYSQL_USER" ping >/dev/null 2>&1; then
    say "连不上 MySQL：${MYSQL_USER}@${MYSQL_HOST}:${MYSQL_PORT}"
    exit 1
  fi
fi

# 未开 binlog 时，「全备即最新」成立，但无法做时间点恢复（PITR）——明确告警而不是静默
LOG_BIN="$(run_sql 'select @@log_bin' || true)"
if [ -n "$LOG_BIN" ] && [ "$LOG_BIN" != "1" ]; then
  say "警告：@@log_bin=${LOG_BIN}，本备份只能恢复到「最近一次全备」，不支持时间点恢复"
fi

dump_one() {
  local db="$1"
  local base="${OUT_DIR}/${db}-${STAMP}.sql"
  local target="$base"

  if [ "$COMPRESS" = "gzip" ]; then
    target="${base}.gz"
  fi

  if [ "$DRY_RUN" = "1" ]; then
    say "[dry-run] 将导出 ${db} -> ${target}"
    return 0
  fi

  mkdir -p "$OUT_DIR"
  say "导出 ${db} ..."
  # 参数口径同 middleware/README.md：一致性快照 + 例程/触发器/事件 + 二进制安全
  MYSQL_PWD="$MYSQL_PASSWORD" mysqldump \
    -h"$MYSQL_HOST" -P"$MYSQL_PORT" -u"$MYSQL_USER" \
    --single-transaction --routines --triggers --events --hex-blob \
    --default-character-set=utf8mb4 \
    "$db" 2>"${OUT_DIR}/${db}-${STAMP}.err" \
    | $([ "$COMPRESS" = "gzip" ] && echo gzip || echo cat) > "$target"

  # mysqldump 的告警走 stderr，单独留存；有 error 级输出视为失败
  if [ -s "${OUT_DIR}/${db}-${STAMP}.err" ] && grep -qiE '\[error\]' "${OUT_DIR}/${db}-${STAMP}.err"; then
    say "导出 ${db} 报错，详见 ${OUT_DIR}/${db}-${STAMP}.err"
    return 1
  fi
  rm -f "${OUT_DIR}/${db}-${STAMP}.err"
  say "完成 ${db}：$(du -h "$target" | cut -f1) ${target}"
}

if [ "$DRY_RUN" = "1" ]; then
  for db in $DB_LIST; do dump_one "$db"; done
  say "[dry-run] 结束，未产生任何文件"
  exit 0
fi

mkdir -p "$OUT_DIR"
failed=0
for db in $DB_LIST; do
  dump_one "$db" || failed=$((failed + 1))
done
if [ "$failed" -gt 0 ]; then
  say "有 ${failed} 个库导出失败，本轮不按成功处理（不写 SHA256SUMS、不清理旧备份）"
  exit 1
fi

( cd "$OUT_DIR" && sha256sum ./*.sql* > SHA256SUMS )
say "校验和：${OUT_DIR}/SHA256SUMS"

# 异机存放：优先 rsync，其次 scp（本机 Windows 环境常见只有 scp）
# REMOTE_HOST 只写 user@host；远端目录用 REMOTE_DIR，默认当前目录
if [ -n "$REMOTE_HOST" ]; then
  if command -v rsync >/dev/null 2>&1; then
    rsync -az --relative "$OUT_DIR" "${REMOTE_HOST}:${REMOTE_DIR}/" \
      && say "已同步到异机：${REMOTE_HOST}:${REMOTE_DIR}"
  elif command -v scp >/dev/null 2>&1; then
    ssh "$REMOTE_HOST" "mkdir -p '${REMOTE_DIR}'" 2>/dev/null || true
    scp -r "$OUT_DIR" "${REMOTE_HOST}:${REMOTE_DIR}/" \
      && say "已同步到异机（scp）：${REMOTE_HOST}:${REMOTE_DIR}"
  else
    say "警告：本机既无 rsync 也无 scp，跳过异机存放（备份只在本地，不满足离线留存要求）"
  fi
fi

# 保留期清理：本地 + 异机
if [ "$KEEP_DAYS" -gt 0 ]; then
  deleted=$(find "$BACKUP_DIR" -maxdepth 1 -type d -name 'mysql-*' -mtime "+${KEEP_DAYS}" | wc -l)
  find "$BACKUP_DIR" -maxdepth 1 -type d -name 'mysql-*' -mtime "+${KEEP_DAYS}" -exec rm -rf {} +
  say "清理 ${KEEP_DAYS} 天前的本地备份目录 ${deleted} 个"
  if [ -n "$REMOTE_HOST" ] && command -v ssh >/dev/null 2>&1; then
    ssh "$REMOTE_HOST" "find '${REMOTE_DIR}' -maxdepth 1 -type d -name 'mysql-*' -mtime '+${KEEP_DAYS}' -exec rm -rf {} +" 2>/dev/null \
      && say "异机同步清理完成" || say "异机清理失败（不影响本地备份有效性，请手工核对）"
  fi
fi

say "全部完成：${OUT_DIR}"
exit 0
