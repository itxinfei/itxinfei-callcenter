#!/usr/bin/env bash
# 装定时语音下发：每 N 分钟拉一次清单，拉到新文件自动重载队列
#
# 用法（在 PBX 主机执行一次）：
#   bash install-cron.sh                            # 默认 5 分钟、http://192.168.20.1:8080
#   INTERVAL=10 API=http://x.x.x.x:8080 bash install-cron.sh
#   bash install-cron.sh --remove                   # 卸载
#
# 为什么交给 cron 而不是后端定时任务：后端只管出清单，PBX 自己拉最省事，
# 后端重启/换机/加节点都不用同步改这边，坏了也只影响这一台。

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SYNC="${SCRIPT_DIR}/sync-voice.sh"
API="${API:-http://192.168.20.1:8080}"
INTERVAL="${INTERVAL:-5}"
LOG_FILE="${LOG_FILE:-/var/log/itxinfei-callcenter-sync-voice.log}"
MARK="# itxinfei-callcenter-sync-voice"

if [ "${1:-}" = "--remove" ]; then
    crontab -l 2>/dev/null | grep -v "${MARK}" | crontab -
    echo "已卸载语音下发定时任务"
    exit 0
fi

if [ ! -f "$SYNC" ]; then
    echo "找不到 ${SYNC}" >&2
    exit 1
fi
if ! command -v jq >/dev/null 2>&1; then
    echo "需要 jq，先装：apt-get install -y jq" >&2
    exit 1
fi

CRON_LINE="*/${INTERVAL} * * * * PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin API=${API} RELOAD=1 bash ${SYNC} >> ${LOG_FILE} 2>&1  ${MARK}"

# 先删旧的同名任务再写，重复执行不会叠出多条
EXISTING="$(crontab -l 2>/dev/null | grep -v "${MARK}" || true)"
printf '%s\n%s\n' "${EXISTING}" "${CRON_LINE}" | crontab -

echo "已安装："
crontab -l | grep "${MARK}"
echo "日志：${LOG_FILE}"
echo "手动跑一次验证：API=${API} RELOAD=1 bash ${SYNC}"
