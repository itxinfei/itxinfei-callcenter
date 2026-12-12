#!/usr/bin/env bash

# 测试话机口令我（不再写死）：export ITXINFEI_CALLCENTER_SIP_PASSWORD=... 后使用
: "${ITXINFEI_CALLCENTER_SIP_PASSWORD:?need ITXINFEI_CALLCENTER_SIP_PASSWORD}"

# 阶梯压测 v2：瞬时发起，压测期间循环采样通道峰值与 CPU 峰值
HOST=192.168.20.88
TARGET=${1:-4000}
LEVELS=${2:-"200 300 500 800"}
SC=$HOME/loadtest/scenarios/uac_auth.xml
OUT=/tmp/ladder_result.csv

echo "level,total,success,failed,peak_channels,max_cpu,host_load" > "$OUT"
A() { docker exec asterisk asterisk -rx "$1" 2>&1; }

for N in $LEVELS; do
  echo "===== level $N ====="
  sipp "$HOST:5060" -sf "$SC" -s "$TARGET" -au 9000 -ap ${ITXINFEI_CALLCENTER_SIP_PASSWORD} \
    -m "$N" -l "$N" -r "$N" > "/tmp/ladder_${N}.log" 2>&1 &
  PID=$!

  MAXCH=0
  MAXCPU=0
  SAMP=0
  while kill -0 "$PID" 2>/dev/null; do
    c=$(A 'core show channels count' | head -1 | awk '{print $1}')
    [ -n "$c" ] && [ "$c" -gt "$MAXCH" ] 2>/dev/null && MAXCH=$c
    if [ $((SAMP % 6)) -eq 0 ]; then
      cpu=$(docker stats --no-stream --format '{{.CPUPerc}}' asterisk 2>/dev/null | tr -d '%')
      [ -n "$cpu" ] && MAXCPU=$(awk -v a="$cpu" -v b="$MAXCPU" 'BEGIN{print (a>b?a:b)}')
    fi
    SAMP=$((SAMP + 1))
    sleep 0.4
  done

  wait "$PID"
  rc=$?
  LOAD=$(awk '{print $1}' /proc/loadavg)
  TOT=$(grep -E 'Total Calls created' "/tmp/ladder_${N}.log" | tail -1 | awk '{print $NF}')
  SUCCESS=$(grep -E 'Successful call' "/tmp/ladder_${N}.log" | tail -1 | awk '{print $NF}')
  FAILED=$(grep -E 'Failed call' "/tmp/ladder_${N}.log" | tail -1 | awk '{print $NF}')
  echo "end: rc=$rc total=${TOT:-0} success=${SUCCESS:-0} failed=${FAILED:-0} peak_channels=$MAXCH max_cpu=$MAXCPU% load=$LOAD"
  echo "$N,${TOT:-0},${SUCCESS:-0},${FAILED:-0},$MAXCH,$MAXCPU,$LOAD" >> "$OUT"

  if [ "${FAILED:-0}" -gt 0 ]; then
    echo "失败原因分布:"
    grep -oE '(401|403|404|408|480|486|503|Timeout|UDP)' "/tmp/ladder_${N}.log" | sort | uniq -c | head -6
  fi
  sleep 3
done

echo "== 结果表 =="
cat "$OUT"
