#!/usr/bin/env bash
# =============================================================================
# itxinfei-callcenter 发布回滚
#
# 对应 docs/74 §5.2（O4）：镜像 tag 回退 + 数据库逆序脚本 + 冒烟。
#
# 用法：
#   bash rollback.sh --to-tag 1.0.9
#   bash rollback.sh --to-tag 1.0.9 --asterisk-tag 22
#   bash rollback.sh --to-tag 1.0.9 --run-db-rollback sql/rollback/xxx.sql   # 需二次确认
#
# 环境变量：
#   TO_TAG            目标 boot tag（可用 --to-tag 覆盖）；缺省时取状态文件里的上一次 tag
#   ASTERISK_IMAGE_TAG 可选，同时回退 Asterisk tag
#   SMOKE             可选命令，收尾冒烟
#
# 安全口径：
#   - 镜像回退是主要手段，本身可逆（再发一次新版本即可），脚本会直接执行。
#   - 数据库逆序脚本**不自动执行**：必须显式 --run-db-rollback 并在提示后输入 yes。
#     因为 DROP/TRUNCATE 类回滚不可逆，且「新版本的 DDL 是否可逆」只有作者清楚。
# =============================================================================
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"
COMPOSE_DIR="$ROOT/scripts/deploy"
STATE_FILE="${STATE_FILE:-$SCRIPT_DIR/state.json}"

TO_TAG="${TO_TAG:-}"
ASTERISK_IMAGE_TAG="${ASTERISK_IMAGE_TAG:-}"
DB_ROLLBACK=""
while [ $# -gt 0 ]; do
  case "$1" in
    --to-tag) TO_TAG="$2"; shift ;;
    --asterisk-tag) ASTERISK_IMAGE_TAG="$2"; shift ;;
    --run-db-rollback) DB_ROLLBACK="$2"; shift ;;
    *) echo "未知参数：$1" >&2; exit 2 ;;
  esac
  shift
done

say() { echo "[$(date '+%F %T')] $*"; }
fail() { say "失败：$*"; exit 1; }

read_state() { [ -f "$STATE_FILE" ] && cat "$STATE_FILE" 2>/dev/null || true; }
state_get() { read_state | grep -o "\"$1\"[: ]*\"[^\"]*\"" | head -1 | sed 's/.*"\([^"]*\)"$/\1/' || true; }

CURRENT_TAG="$(state_get currentBootTag)"
PREVIOUS_TAG="$(state_get previousBootTag)"

if [ -z "$TO_TAG" ]; then
  TO_TAG="$PREVIOUS_TAG"
fi
[ -n "$TO_TAG" ] || fail "无法确定回退目标 tag（--to-tag 或状态文件里的 previousBootTag 都为空）"

command -v docker >/dev/null 2>&1 || fail "缺少 docker"
docker compose version >/dev/null 2>&1 || fail "docker compose 不可用"

say "回滚：boot ${CURRENT_TAG:-未知} -> ${TO_TAG}"

export BOOT_IMAGE_TAG="$TO_TAG"
say "切换 boot 镜像并重建容器 ..."
docker compose -f "$COMPOSE_DIR/boot/docker-compose.yml" up -d --no-deps itxinfei-callcenter-boot

if [ -n "$ASTERISK_IMAGE_TAG" ]; then
  export ASTERISK_IMAGE_TAG
  say "切换 Asterisk 镜像 ..."
  docker compose -f "$COMPOSE_DIR/asterisk/docker-compose.yml" up -d --no-deps asterisk
fi

say "等待容器健康 ..."
healthy=0
for i in $(seq 1 18); do
  status=$(docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' \
    itxinfei-callcenter-boot 2>/dev/null || echo "unknown")
  if [ "$status" = "healthy" ] || [ "$status" = "running" ]; then
    healthy=1
    say "boot 容器状态：$status"
    break
  fi
  sleep 10
done
[ "$healthy" = "1" ] || fail "回滚后 boot 容器 180s 内未进入 running/healthy"

# ---- 数据库逆序脚本：默认只列清单，不执行 ----
if [ -n "$DB_ROLLBACK" ]; then
  [ -f "$DB_ROLLBACK" ] || [ -f "$ROOT/$DB_ROLLBACK" ] || fail "找不到回滚脚本：$DB_ROLLBACK"
  echo "即将执行数据库回滚脚本：$DB_ROLLBACK" >&2
  echo "该操作可能不可逆（DROP/TRUNCATE/DELETE）。确认请回复 yes：" >&2
  read -r answer
  if [ "$answer" != "yes" ]; then
    say "已取消数据库回滚（镜像回退不受影响）"
  else
    MYSQL_PWD="${MYSQL_PASSWORD:?执行数据库回滚需要 MYSQL_PASSWORD}" \
      mysql -h"${MYSQL_HOST:-127.0.0.1}" -P"${MYSQL_PORT:-3306}" \
      -u"${MYSQL_USER:-root}" --default-character-set=utf8mb4 \
      "${MYSQL_DATABASE:-itxinfei_callcenter}" < "$DB_ROLLBACK"
    say "数据库回滚脚本已执行：$DB_ROLLBACK"
  fi
else
  candidates="$(find "$ROOT/sql/rollback" -maxdepth 1 -type f -name '*.sql' 2>/dev/null | sort || true)"
  if [ -n "$candidates" ]; then
    say "sql/rollback/ 下可用逆序脚本（本次未执行，按需手工跑）："
    echo "$candidates" | sed 's/^/    /'
  else
    say "sql/rollback/ 无逆序脚本。若本次发布含不可逆 DDL，请先补脚本再决定是否回退数据。"
  fi
fi

mkdir -p "$SCRIPT_DIR"
cat > "$STATE_FILE" <<EOF
{
  "currentBootTag": "${TO_TAG}",
  "previousBootTag": "${CURRENT_TAG}",
  "asteriskImageTag": "${ASTERISK_IMAGE_TAG}",
  "rolledBackAt": "$(date '+%F %T')"
}
EOF
say "状态已写入：$STATE_FILE"

if [ -n "${SMOKE:-}" ]; then
  say "执行冒烟：$SMOKE"
  eval "$SMOKE"
elif [ -f "$ROOT/scripts/smoke-test.ps1" ] && command -v pwsh >/dev/null 2>&1; then
  say "执行冒烟：scripts/smoke-test.ps1"
  pwsh -NoProfile -File "$ROOT/scripts/smoke-test.ps1" || say "冒烟未全绿，请结合业务判断"
fi

say "回滚完成：boot tag=${TO_TAG}"
