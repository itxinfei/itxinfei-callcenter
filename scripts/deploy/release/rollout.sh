#!/usr/bin/env bash
# =============================================================================
# itxinfei-callcenter 灰度发布（单实例口径）
#
# 对应 docs/74 §5.2（O4）：固定顺序 中间件 → 单实例 boot（换镜像 tag）→
# 观察 15 分钟 → 收尾。多实例灰度（按比例切流）不在本脚本范围：项目当前是
# 单实例部署，多实例需要先落地 AMI 选主（docs/71）。
#
# 用法：
#   BOOT_IMAGE_TAG=1.0.10 bash rollout.sh
#   BOOT_IMAGE_TAG=1.0.10 ASTERISK_IMAGE_TAG=23 OBSERVE_MINUTES=5 bash rollout.sh
#   BOOT_IMAGE_TAG=1.0.10 ROLLBACK_ON_FAIL=1 bash rollout.sh
#
# 环境变量：
#   BOOT_IMAGE_TAG     必填，boot 新镜像 tag
#   ASTERISK_IMAGE_TAG 可选，同时换 Asterisk 镜像 tag
#   OBSERVE_MINUTES    观察时长，默认 15
#   OBSERVE_INTERVAL   每轮间隔秒，默认 60
#   MAX_ERROR_PER_ROUND 每轮允许的 ERROR 日志行数上限，超过即判失败，默认 50
#   ROLLBACK_ON_FAIL   1 = 判定失败时自动调用 rollback.sh（默认 0，只提示）
#   SMOKE              可选命令，收尾冒烟；默认检测到 scripts/smoke-test.ps1 时用 pwsh 跑
#   STATE_FILE         状态文件，默认脚本目录下 state.json（不入库）
#
# 说明：观察指标只采「能自动拿到的」（容器状态、最近 ERROR 行数、可选 CDR 增量）。
#       错误率/P95 需要 Prometheus/监控端点，本项目尚未接入，脚本会明确打印
#       需人工核对的命令，不假装有数据。
# =============================================================================
set -euo pipefail

BOOT_IMAGE_TAG="${BOOT_IMAGE_TAG:?need BOOT_IMAGE_TAG}"
ASTERISK_IMAGE_TAG="${ASTERISK_IMAGE_TAG:-}"
OBSERVE_MINUTES="${OBSERVE_MINUTES:-15}"
OBSERVE_INTERVAL="${OBSERVE_INTERVAL:-60}"
MAX_ERROR_PER_ROUND="${MAX_ERROR_PER_ROUND:-50}"
ROLLBACK_ON_FAIL="${ROLLBACK_ON_FAIL:-0}"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"
COMPOSE_DIR="$ROOT/scripts/deploy"
STATE_FILE="${STATE_FILE:-$SCRIPT_DIR/state.json}"

say() { echo "[$(date '+%F %T')] $*"; }
fail() { say "失败：$*"; exit 1; }

for bin in docker; do
  command -v "$bin" >/dev/null 2>&1 || fail "缺少 $bin（本机无 docker 时无法执行本脚本）"
done
docker compose version >/dev/null 2>&1 || fail "docker compose 不可用"

read_state() { [ -f "$STATE_FILE" ] && cat "$STATE_FILE" 2>/dev/null || true; }
state_get() { read_state | grep -o "\"$1\"[: ]*\"[^\"]*\"" | head -1 | sed 's/.*"\([^"]*\)"$/\1/' || true; }

PREVIOUS_BOOT_TAG="$(state_get currentBootTag)"
say "发布前状态：boot tag=${PREVIOUS_BOOT_TAG:-未知}，新 tag=${BOOT_IMAGE_TAG}"

compose_up() {
  local file="$1" service="${2:-}"
  say "docker compose up -d ${service:-}（${file}）"
  if [ -n "$service" ]; then
    docker compose -f "$COMPOSE_DIR/$file" up -d --no-deps "$service"
  else
    docker compose -f "$COMPOSE_DIR/$file" up -d
  fi
}

# ---- 1. 中间件 ----
# 中间件编排不含应用 tag，重复执行是幂等的：版本不变则无操作，变了则按新 tag 重建
compose_up middleware/docker-compose.yml

# ---- 2. boot 换 tag ----
export BOOT_IMAGE_TAG
compose_up boot/docker-compose.yml itxinfei-callcenter-boot

# ---- 3. Asterisk（可选）----
if [ -n "$ASTERISK_IMAGE_TAG" ]; then
  export ASTERISK_IMAGE_TAG
  # 持久化 bind 目录（批 67 起仓库 compose 把 5 个运行态目录改为 bind）：
  # docker 对不存在的 bind 源会自动建成 root:root 755 空目录，Asterisk 容器以 root 运行不受权限影响，
  # 但空目录＝dialplan / 证书 / 语音全丢。这里预建并显式告警，避免静默放行。
  # 首次在新机部署时，需先把这些目录从既有运行态同步过来（88 的备份见 docs/64 §98.4 动作 E）。
  volroot="$COMPOSE_DIR/asterisk/volumes"
  mkdir -p "$volroot/etc-asterisk" "$volroot/spool" "$volroot/keys" "$volroot/phoneprov" "$volroot/sounds"
  for d in etc-asterisk spool keys phoneprov sounds; do
    if [ -z "$(ls -A "$volroot/$d" 2>/dev/null)" ]; then
      say "警告：$volroot/$d 为空——重建后 Asterisk 该目录无配置/数据，首次部署请先从既有运行态同步"
    fi
  done
  compose_up asterisk/docker-compose.yml asterisk
fi

# ---- 4. 健康等待（最多 180s）----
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
[ "$healthy" = "1" ] || fail "boot 容器 180s 内未进入 running/healthy"

# ---- 5. 观察窗口 ----
rounds=$(( OBSERVE_MINUTES * 60 / OBSERVE_INTERVAL ))
[ "$rounds" -lt 1 ] && rounds=1
say "进入观察：${OBSERVE_MINUTES} 分钟，共 ${rounds} 轮（每轮 ${OBSERVE_INTERVAL}s，ERROR 上限 ${MAX_ERROR_PER_ROUND}/轮）"
observe_failed=0
for r in $(seq 1 "$rounds"); do
  sleep "$OBSERVE_INTERVAL"
  errors=$(docker logs --since "${OBSERVE_INTERVAL}s" itxinfei-callcenter-boot 2>&1 | grep -c 'ERROR' || true)
  status=$(docker inspect -f '{{.State.Status}}' itxinfei-callcenter-boot 2>/dev/null || echo unknown)
  say "第 ${r}/${rounds} 轮：容器=${status}，最近 ${OBSERVE_INTERVAL}s ERROR=${errors}"
  if [ "$status" != "running" ] || [ "$errors" -gt "$MAX_ERROR_PER_ROUND" ]; then
    observe_failed=1
    say "判定异常：容器状态=${status} 或 ERROR 超阈值（>${MAX_ERROR_PER_ROUND}）"
    break
  fi
done

# ---- 6. 收尾 ----
if [ "$observe_failed" = "1" ]; then
  if [ "$ROLLBACK_ON_FAIL" = "1" ] && [ -n "$PREVIOUS_BOOT_TAG" ]; then
    say "自动回滚到 ${PREVIOUS_BOOT_TAG}"
    bash "$SCRIPT_DIR/rollback.sh" --to-tag "$PREVIOUS_BOOT_TAG"
    fail "观察未通过，已回滚"
  fi
  fail "观察未通过（未自动回滚：ROLLBACK_ON_FAIL=${ROLLBACK_ON_FAIL}，上一 tag=${PREVIOUS_BOOT_TAG:-未知}）。手工核对后执行：bash scripts/deploy/release/rollback.sh --to-tag ${PREVIOUS_BOOT_TAG:-<上一次 tag>}"
fi

mkdir -p "$SCRIPT_DIR"
cat > "$STATE_FILE" <<EOF
{
  "currentBootTag": "${BOOT_IMAGE_TAG}",
  "previousBootTag": "${PREVIOUS_BOOT_TAG}",
  "asteriskImageTag": "${ASTERISK_IMAGE_TAG}",
  "releasedAt": "$(date '+%F %T')"
}
EOF
say "状态已写入：$STATE_FILE"

# 监控口径缺口：错误率与 P95 需要外部监控，这里明确列出人工核对入口
say "需人工核对（本项目尚未接入指标端点）：错误率 <1%、核心接口 P95 未翻倍、CDR 无无法解释的差异、AMI 未断连"

if [ -n "${SMOKE:-}" ]; then
  say "执行冒烟：$SMOKE"
  eval "$SMOKE"
elif [ -f "$ROOT/scripts/smoke-test.ps1" ] && command -v pwsh >/dev/null 2>&1; then
  say "执行冒烟：scripts/smoke-test.ps1"
  pwsh -NoProfile -File "$ROOT/scripts/smoke-test.ps1" || say "冒烟未全绿，请结合观察结果判断"
fi

say "发布完成：boot tag=${BOOT_IMAGE_TAG}"
