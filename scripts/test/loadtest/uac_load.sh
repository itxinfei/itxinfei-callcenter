#!/usr/bin/env bash
# SIPp 并发呼叫压测
# 用法：uac_load.sh [目标host] [被叫号码] [总呼叫数] [并发数] [每通保持毫秒]
# 示例：uac_load.sh 192.168.20.88 robot 200 200 3000
set -uo pipefail

HOST=${1:-192.168.20.88}
TARGET=${2:-robot}
TOTAL=${3:-200}
CONC=${4:-200}
HOLD=${5:-3000}
PORT=${6:-5060}

echo "== 压测参数 =="
echo "target=sip:$TARGET@$HOST:$PORT total=$TOTAL concurrency=$CONC hold=${HOLD}ms"

RESULT=/tmp/sipp_uac_$(date +%H%M%S).log
sipp "$HOST:$PORT" -sn uac -s "$TARGET" \
  -m "$TOTAL" -c "$CONC" -d "$HOLD" -t u1 \
  -trace_msg -message_file /tmp/sipp_msgs_$$.log \
  -trace_stat -stf /tmp/sipp_stats_$$.csv \
  2>&1 | tee "$RESULT" | tail -20

echo "== 统计文件 =="
ls -l /tmp/sipp_stats_$$.csv 2>/dev/null

echo "== Asterisk 当前通道 =="
docker exec asterisk asterisk -rx 'core show channels count' 2>/dev/null
