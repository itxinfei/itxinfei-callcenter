#!/usr/bin/env bash
# =============================================================================
# 轻量结构迁移器（M3 批 5 · M1，docs/74 §五 5.3；P-3 定稿：自建，不引入 Flyway）
#
# 干什么：按文件名升序执行 sql/migrate/ 下未应用的迁移脚本，逐条记账到
#          schema_version（version / applied_at / checksum / success）。
# 幂等：重跑时已成功的脚本按 sha256 跳过；已应用脚本被改动（checksum 变了）
#       直接报错退出，不允许悄悄重跑（防止结构漂移不可追溯）。
# 中断续跑：执行到一半失败后，修复脚本或环境再跑一次即可，已成功的不重跑；
#       上次失败的脚本在 schema_version 里是 success=0，会被重新执行。
#
# 用法：
#   bash migrate.sh                             # 对默认库执行
#   bash migrate.sh --dry-run                   # 只看将要执行什么，不动库
#   bash migrate.sh --list                      # 列出所有脚本与当前状态
#   MIGRATION_DIR=/sql/migrate bash migrate.sh  # 容器内目录
#
# 环境变量（都可以加 MIGRATE_ 前缀覆盖，便于与部署脚本的其他变量区分）：
#   MYSQL_HOST / MYSQL_PORT / MYSQL_USER / MYSQL_PASSWORD   目标库连接；密码必填
#   MYSQL_DATABASE        目标库，默认 itxinfei_callcenter
#   MIGRATION_DIR         脚本目录，默认依次找 <repo>/sql/migrate、/sql/migrate、./sql/migrate
#   MIGRATE_LOG           执行日志文件（追加，终端同步可见），默认只打终端
#
# 退出码：0 全部成功（含全部跳过）；1 有脚本执行失败；2 环境/参数/校验失败
# =============================================================================
set -uo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

MYSQL_HOST="${MIGRATE_MYSQL_HOST:-${MYSQL_HOST:-127.0.0.1}}"
MYSQL_PORT="${MIGRATE_MYSQL_PORT:-${MYSQL_PORT:-3306}}"
MYSQL_USER="${MIGRATE_MYSQL_USER:-${MYSQL_USER:-root}}"
MYSQL_PASSWORD="${MIGRATE_MYSQL_PASSWORD:-${MYSQL_PASSWORD:-}}"
DATABASE="${MIGRATE_DATABASE:-${MYSQL_DATABASE:-itxinfei_callcenter}}"
MIGRATION_DIR="${MIGRATION_DIR:-${MIGRATE_DIR:-}}"
LOG_FILE="${MIGRATE_LOG:-}"

DRY_RUN=0
LIST_ONLY=0
while [ $# -gt 0 ]; do
  case "$1" in
    --dry-run) DRY_RUN=1 ;;
    --list)    LIST_ONLY=1 ;;
    *) echo "未知参数：$1（支持 --dry-run / --list）" >&2; exit 2 ;;
  esac
  shift
done

say() { echo "[$(date '+%F %T')] $*"; }
die() { say "失败：$*" >&2; exit "${2:-2}"; }

[ -n "$MYSQL_PASSWORD" ] || die "缺少数据库密码：请设置 MIGRATE_MYSQL_PASSWORD 或 MYSQL_PASSWORD"
command -v mysql     >/dev/null 2>&1 || die "缺少 mysql 客户端"
command -v sha256sum >/dev/null 2>&1 || die "缺少 sha256sum"

if [ -z "$MIGRATION_DIR" ]; then
  for cand in "$SCRIPT_DIR/../../sql/migrate" "/sql/migrate" "./sql/migrate"; do
    if [ -d "$cand" ]; then MIGRATION_DIR="$cand"; break; fi
  done
fi
[ -n "$MIGRATION_DIR" ] && [ -d "$MIGRATION_DIR" ] || die "找不到迁移脚本目录（用 MIGRATION_DIR 指定）"

if [ -n "$LOG_FILE" ]; then
  mkdir -p "$(dirname "$LOG_FILE")" 2>/dev/null || true
  exec > >(tee -a "$LOG_FILE") 2>&1
fi

mysql_cli() { MYSQL_PWD="$MYSQL_PASSWORD" mysql -h"$MYSQL_HOST" -P"$MYSQL_PORT" -u"$MYSQL_USER" --default-character-set=utf8mb4 "$@"; }
sql_q() { mysql_cli -D "$DATABASE" -N -B -e "$1" 2>/dev/null | tr -d '\r'; }

# 1) 版本表（幂等；DDL 内嵌，避免 SQL 文件进公网仓库）
if [ "$DRY_RUN" != "1" ]; then
  mysql_cli -D "$DATABASE" <<'SQL' || die "schema_version 建表失败"
CREATE TABLE IF NOT EXISTS `schema_version` (
  `version` varchar(128) NOT NULL COMMENT '迁移脚本文件名（不含 .sql）',
  `applied_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '首次成功应用时间',
  `checksum` char(64) NOT NULL COMMENT '脚本 sha256',
  `success` tinyint(1) NOT NULL DEFAULT 1 COMMENT '1成功 0上次失败',
  PRIMARY KEY (`version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据库结构迁移版本';
SQL
fi

mapfile -t FILES < <(find "$MIGRATION_DIR" -maxdepth 1 -type f -name '*.sql' ! -name '*-rollback.sql' | sort)
[ ${#FILES[@]} -gt 0 ] || die "迁移目录里没有 .sql：$MIGRATION_DIR"

# 2) --list：只报状态
if [ "$LIST_ONLY" = "1" ]; then
  printf '%-46s %-10s %-66s\n' VERSION STATUS CHECKSUM
  for f in "${FILES[@]}"; do
    ver="$(basename "$f" .sql)"
    sum="$(sha256sum "$f" | cut -d' ' -f1)"
    row="$(sql_q "SELECT checksum,success FROM schema_version WHERE version='$ver'")"
    if [ -z "$row" ]; then
      printf '%-46s %-10s %-66s\n' "$ver" PENDING "$sum"
    else
      old_sum="$(echo "$row" | awk '{print $1}')"
      old_ok="$(echo "$row" | awk '{print $2}')"
      if [ "$old_sum" != "$sum" ]; then status="CHANGED"
      elif [ "$old_ok" = "1" ];  then status="APPLIED"
      else status="FAILED"; fi
      printf '%-46s %-10s %-66s\n' "$ver" "$status" "$old_sum"
    fi
  done
  exit 0
fi

# 3) 顺序执行
say "目标库 ${MYSQL_USER}@${MYSQL_HOST}:${MYSQL_PORT}/${DATABASE}，脚本目录 ${MIGRATION_DIR}（共 ${#FILES[@]} 个）"
applied=0; skipped=0
for f in "${FILES[@]}"; do
  ver="$(basename "$f" .sql)"
  case "$ver" in
    *[!A-Za-z0-9_.-]*) die "版本名含非法字符：$ver" ;;
  esac
  sum="$(sha256sum "$f" | cut -d' ' -f1)"
  row="$(sql_q "SELECT checksum,success FROM schema_version WHERE version='$ver'")"
  old_sum=""; old_ok=""
  if [ -n "$row" ]; then
    old_sum="$(echo "$row" | awk '{print $1}')"
    old_ok="$(echo "$row" | awk '{print $2}')"
  fi

  if [ -n "$old_sum" ] && [ "$old_sum" = "$sum" ] && [ "$old_ok" = "1" ]; then
    say "跳过（已应用）：$ver"
    skipped=$((skipped+1)); continue
  fi
  if [ -n "$old_sum" ] && [ "$old_sum" != "$sum" ]; then
    die "已应用脚本被改动：$ver（库内 ${old_sum} / 当前 ${sum}）。先人工核对差异，再决定清理 schema_version 该行还是恢复脚本内容"
  fi

  say "执行：$ver"
  if [ "$DRY_RUN" = "1" ]; then
    applied=$((applied+1)); continue
  fi
  if mysql_cli -D "$DATABASE" -t < "$f"; then
    sql_q "INSERT INTO schema_version(version, checksum, success) VALUES('$ver', '$sum', 1) ON DUPLICATE KEY UPDATE checksum=VALUES(checksum), success=1" \
      || die "记账失败：$ver"
    applied=$((applied+1))
  else
    sql_q "INSERT INTO schema_version(version, checksum, success) VALUES('$ver', '$sum', 0) ON DUPLICATE KEY UPDATE checksum=VALUES(checksum), success=0" || true
    say "执行失败：$ver（已记 success=0，修好后重跑本脚本可续跑）"
    exit 1
  fi
done

say "完成：执行 ${applied}，跳过 ${skipped}，总计 ${#FILES[@]}"
exit 0
