#!/usr/bin/env bash
# =============================================================================
# 双跑比对（M3 批 5 · M3，docs/74 §五 5.3）：影子库 vs 现网库的关键表一致性
#
# 干什么：逐表比对 行数 + 内容校验和（CHECKSUM TABLE），并对指定金额列额外比对
#         求和与 CRC 聚合；任何差异逐行列出来。
# 用途：M3 之类「双跑」改造上线前后，证明新老链路产出的数据一致；也可用于
#       迁移前后比对（迁移后重跑一次，确认没丢没多）。
#
# 用法：
#   bash compare-shadow.sh --db1 itxinfei_callcenter --db2 itxinfei_callcenter_shadow
#   TABLES="tb_log_login tb_core_function" bash compare-shadow.sh --db1 a --db2 b
#   MONEY="call_bill_daily.amount_fen,call_budget.used_fen" bash compare-shadow.sh ...
#   QUICK=1 bash compare-shadow.sh ...     # CHECKSUM TABLE ... QUICK，大表更快但更粗
#
# 环境变量（可用 COMPARE_ 前缀覆盖）：
#   MYSQL_HOST/PORT/USER/PASSWORD   两库在同一实例时的连接参数；密码必填
#   DB1 / DB2                       两个库名，也可用位置参数传入
#   TABLES                          空格分隔的表名，默认见下
#   MONEY                           金额列，格式「表.列」，逗号分隔
#   QUICK                           1 = CHECKSUM TABLE ... QUICK
#
# 退出码：0 完全一致；1 有差异；2 环境/参数失败
# 注意：表不存在时该行记 MISSING 并计入差异，不会静默通过。
# =============================================================================
set -uo pipefail

MYSQL_HOST="${COMPARE_MYSQL_HOST:-${MYSQL_HOST:-127.0.0.1}}"
MYSQL_PORT="${COMPARE_MYSQL_PORT:-${MYSQL_PORT:-3306}}"
MYSQL_USER="${COMPARE_MYSQL_USER:-${MYSQL_USER:-root}}"
MYSQL_PASSWORD="${COMPARE_MYSQL_PASSWORD:-${MYSQL_PASSWORD:-}}"
DB1="${DB1:-}"
DB2="${DB2:-}"
QUICK="${QUICK:-0}"
TABLES="${TABLES:-tb_log_login tb_core_function call_quiet_period call_dnc call_dnc_override call_intercept_log call_line_rate call_bill_daily call_budget cdr_export_audit}"
MONEY="${MONEY:-}"

while [ $# -gt 0 ]; do
  case "$1" in
    --db1) DB1="${2:-}"; shift ;;
    --db2) DB2="${2:-}"; shift ;;
    *) echo "未知参数：$1（支持 --db1 / --db2）" >&2; exit 2 ;;
  esac
  shift
done

say() { echo "[$(date '+%F %T')] $*"; }
die() { say "失败：$*" >&2; exit 2; }

[ -n "$MYSQL_PASSWORD" ] || die "缺少数据库密码：请设置 COMPARE_MYSQL_PASSWORD 或 MYSQL_PASSWORD"
[ -n "$DB1" ] && [ -n "$DB2" ] || die "必须指定 --db1 与 --db2"
command -v mysql >/dev/null 2>&1 || die "缺少 mysql 客户端"

mysql_cli() { MYSQL_PWD="$MYSQL_PASSWORD" mysql -h"$MYSQL_HOST" -P"$MYSQL_PORT" -u"$MYSQL_USER" --default-character-set=utf8mb4 "$@"; }

# 表行数；表不存在返回 MISSING
count_of() { # $1=db $2=table
  local v
  v="$(mysql_cli -N -B -D "$1" -e "SELECT COUNT(*) FROM \`$2\`" 2>/dev/null)" || v="MISSING"
  echo "${v:-MISSING}"
}

# 内容校验和；表不存在返回 MISSING，空表为 0
checksum_of() { # $1=db $2=table
  local v
  v="$(mysql_cli -N -B -D "$1" -e "CHECKSUM TABLE \`$2\`$( [ "$QUICK" = "1" ] && echo ' QUICK' )" 2>/dev/null | awk '{print $NF}')"
  [ -n "$v" ] || v="MISSING"
  echo "$v"
}

# 单列聚合：SUM 与 CRC 位异或；列/表不存在返回 NA
money_of() { # $1=db $2=table.column
  local db="$1" tc="$2" t="${2%%.*}" c="${2#*.}" v
  v="$(mysql_cli -N -B -D "$db" -e "SELECT COALESCE(SUM(\`$c\`),0), COALESCE(BIT_XOR(CRC32(CAST(\`$c\` AS CHAR))),0) FROM \`$t\`" 2>/dev/null)" || v="NA"
  [ -n "$v" ] || v="NA"
  echo "$v"
}

diff_count=0
total=0
say "比对 ${MYSQL_HOST}:${MYSQL_PORT} 库 ${DB1} vs ${DB2}（QUICK=${QUICK}）"
printf '%-34s %10s %10s %18s %18s  %s\n' TABLE ROWS_1 ROWS_2 CHECKSUM_1 CHECKSUM_2 VERDICT

for t in $TABLES; do
  total=$((total+1))
  r1="$(count_of "$DB1" "$t")"; r2="$(count_of "$DB2" "$t")"
  s1="$(checksum_of "$DB1" "$t")"; s2="$(checksum_of "$DB2" "$t")"
  if [ "$r1" = "$r2" ] && [ "$s1" = "$s2" ]; then verdict="OK"
  else verdict="DIFF"; diff_count=$((diff_count+1)); fi
  printf '%-34s %10s %10s %18s %18s  %s\n' "$t" "$r1" "$r2" "$s1" "$s2" "$verdict"
done

if [ -n "$MONEY" ]; then
  echo
  printf '%-40s %24s %24s  %s\n' MONEY_COLUMN SUM_1 SUM_2 VERDICT
  IFS=',' read -ra COLS <<< "$MONEY"
  for tc in "${COLS[@]}"; do
    tc="$(echo "$tc" | xargs)"
    [ -z "$tc" ] && continue
    m1="$(money_of "$DB1" "$tc")"; m2="$(money_of "$DB2" "$tc")"
    if [ "$m1" = "$m2" ]; then verdict="OK"
    else verdict="DIFF"; diff_count=$((diff_count+1)); fi
    printf '%-40s %24s %24s  %s\n' "$tc" "$m1" "$m2" "$verdict"
  done
fi

echo
if [ "$diff_count" -eq 0 ]; then
  say "一致：${total} 张表无差异"
  exit 0
else
  say "存在差异：${diff_count} 项（表 ${total} 张），需人工核对"
  exit 1
fi
