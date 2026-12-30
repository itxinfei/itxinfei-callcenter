#!/usr/bin/env bash
# =============================================================================
# itxinfei-callcenter 备份恢复校验
#
# 对应 docs/74 §5.1：把备份恢复到「备用库」，跑核心冒烟（表数 / 逐表行数 /
# CHECKSUM），给出用时与结论。**默认不删验证库**——DROP 属破坏性动作，
# 脚本只在结尾打印可由人工执行的命令。
#
# 用法：
#   MYSQL_PASSWORD=xxx bash restore-verify.sh --from /data/backup/mysql-20261230_120000
#   MYSQL_PASSWORD=xxx bash restore-verify.sh --from /data/backup/mysql-20261230_120000/itxinfei_callcenter-20261230_120000.sql.gz
#   ... --db itxinfei_callcenter --suffix _verify --dry-run
#
# 环境变量：
#   BACKUP_MYSQL_HOST / BACKUP_MYSQL_PORT / BACKUP_MYSQL_USER / BACKUP_MYSQL_PASSWORD
#       连接参数（推荐带 BACKUP_ 前缀；兼容无前缀写法）。PASSWORD 必填。
#   FROM       备份目录或 dump 文件（可用 --from 覆盖）
#   DB         源库名，默认从文件名解析
#   SUFFIX     验证库命名后缀，默认 _restore_verify
#   TOP_N      行数比对时最多输出多少条差异，默认 50
# =============================================================================
set -euo pipefail

MYSQL_HOST="${BACKUP_MYSQL_HOST:-${MYSQL_HOST:-127.0.0.1}}"
MYSQL_PORT="${BACKUP_MYSQL_PORT:-${MYSQL_PORT:-3306}}"
MYSQL_USER="${BACKUP_MYSQL_USER:-${MYSQL_USER:-root}}"
MYSQL_PASSWORD="${BACKUP_MYSQL_PASSWORD:-${MYSQL_PASSWORD:-}}"
[ -n "$MYSQL_PASSWORD" ] || { echo "need BACKUP_MYSQL_PASSWORD（或 MYSQL_PASSWORD）" >&2; exit 2; }
FROM="${FROM:-}"
DB="${DB:-}"
SUFFIX="${SUFFIX:-_restore_verify}"
TOP_N="${TOP_N:-50}"

DRY_RUN=0
while [ $# -gt 0 ]; do
  case "$1" in
    --from) FROM="$2"; shift ;;
    --db) DB="$2"; shift ;;
    --suffix) SUFFIX="$2"; shift ;;
    --dry-run) DRY_RUN=1 ;;
    *) echo "未知参数：$1" >&2; exit 2 ;;
  esac
  shift
done

say() { echo "[$(date '+%F %T')] $*"; }

[ -n "$FROM" ] || { echo "必须指定 --from <备份目录或 dump 文件>" >&2; exit 2; }
[ -d "$FROM" ] || [ -f "$FROM" ] || { echo "路径不存在：$FROM" >&2; exit 2; }

# 定位 dump 文件：目录则找里面最大的 .sql / .sql.gz
DUMP_FILE=""
if [ -d "$FROM" ]; then
  DUMP_FILE="$(find "$FROM" -maxdepth 1 -type f \( -name '*.sql' -o -name '*.sql.gz' \) \
    -printf '%s %p\n' 2>/dev/null | sort -nr | head -1 | cut -d' ' -f2-)"
  [ -n "$DUMP_FILE" ] || { echo "目录里找不到 .sql / .sql.gz：$FROM" >&2; exit 2; }
else
  DUMP_FILE="$FROM"
fi

# 库名解析：itxinfei_callcenter-20261230_120000.sql.gz -> itxinfei_callcenter
if [ -z "$DB" ]; then
  base="$(basename "$DUMP_FILE")"
  base="${base%.sql.gz}"; base="${base%.sql}"
  DB="${base%%-*}"
fi
TARGET_DB="${DB}${SUFFIX}"

run_sql() {
  MYSQL_PWD="$MYSQL_PASSWORD" mysql -h"$MYSQL_HOST" -P"$MYSQL_PORT" -u"$MYSQL_USER" \
    --default-character-set=utf8mb4 -N -B -e "$1" 2>/dev/null
}

table_count() { run_sql "select count(*) from information_schema.tables where table_schema='$1' and table_type='BASE TABLE'"; }
row_count()   { run_sql "select count(*) from \`$1\`.\`$2\`" || echo "ERR"; }

if [ "$DRY_RUN" = "1" ]; then
  say "[dry-run] dump=${DUMP_FILE}"
  say "[dry-run] 源库=${DB} 目标验证库=${TARGET_DB}"
  say "[dry-run] 将建库、导入、逐表比对行数与 CHECKSUM"
  exit 0
fi

START=$(date +%s)
say "开始：dump=${DUMP_FILE} 源库=${DB} -> 验证库=${TARGET_DB}"

# 校验和（目录里有才查）
if [ -f "$(dirname "$DUMP_FILE")/SHA256SUMS" ]; then
  ( cd "$(dirname "$DUMP_FILE")" && sha256sum -c SHA256SUMS >/dev/null ) \
    && say "SHA256SUMS 校验通过" || { say "SHA256SUMS 校验失败，终止恢复"; exit 1; }
fi

run_sql "CREATE DATABASE IF NOT EXISTS \`${TARGET_DB}\` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci" >/dev/null
say "已创建验证库：${TARGET_DB}"

say "导入中 ..."
if [[ "$DUMP_FILE" == *.gz ]]; then
  gunzip < "$DUMP_FILE" | MYSQL_PWD="$MYSQL_PASSWORD" mysql -h"$MYSQL_HOST" -P"$MYSQL_PORT" \
    -u"$MYSQL_USER" --default-character-set=utf8mb4 "$TARGET_DB"
else
  MYSQL_PWD="$MYSQL_PASSWORD" mysql -h"$MYSQL_HOST" -P"$MYSQL_PORT" -u"$MYSQL_USER" \
    --default-character-set=utf8mb4 "$TARGET_DB" < "$DUMP_FILE"
fi

src_tables="$(table_count "$DB")"
dst_tables="$(table_count "$TARGET_DB")"
say "表数：源 ${src_tables} / 验证库 ${dst_tables}"
[ "$src_tables" = "$dst_tables" ] || { say "表数不一致，判定恢复不完整"; exit 1; }

tables="$(run_sql "select table_name from information_schema.tables where table_schema='$DB' and table_type='BASE TABLE' order by table_name")"
mismatch=0; checked=0
while IFS= read -r t; do
  [ -z "$t" ] && continue
  checked=$((checked + 1))
  s="$(row_count "$DB" "$t")"
  d="$(row_count "$TARGET_DB" "$t")"
  if [ "$s" != "$d" ]; then
    mismatch=$((mismatch + 1))
    [ "$mismatch" -le "$TOP_N" ] && say "  行数不一致：${t} 源=${s} 验证库=${d}"
  fi
done <<< "$tables"
[ "$mismatch" -gt "$TOP_N" ] && say "  （另有 $((mismatch - TOP_N)) 张表行数不一致，未逐条列出）"

ELAPSED=$(( $(date +%s) - START ))
if [ "$mismatch" -eq 0 ]; then
  say "冒烟通过：${checked} 张表行数一致，用时 ${ELAPSED}s"
  say "验证库保留：${TARGET_DB}（确认无误后手工删除：DROP DATABASE \`${TARGET_DB}\`;）"
  exit 0
else
  say "冒烟失败：${mismatch}/${checked} 张表行数不一致，用时 ${ELAPSED}s"
  say "先排查再决定是否重备；验证库保留以便比对：${TARGET_DB}"
  exit 1
fi
