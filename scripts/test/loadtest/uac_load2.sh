#!/usr/bin/env bash

# 测试话机口令（不再写死）：export ITXINFEI_CALLCENTER_SIP_PASSWORD=... 后使用
: "${ITXINFEI_CALLCENTER_SIP_PASSWORD:?need ITXINFEI_CALLCENTER_SIP_PASSWORD}"

# SIPp 并发呼叫压测（带 digest 认证，打到 Asterisk 的 Echo 测试号 4000）
# 用法：uac_load2.sh [host] [被叫] [总数] [并发] [速率cps]
HOST=${1:-192.168.20.88}
TARGET=${2:-4000}
TOTAL=${3:-200}
CONC=${4:-200}
RATE=${5:-100}
SC=$HOME/loadtest/scenarios/uac_auth.xml

echo "== 参数 =="
echo "host=$HOST target=$TARGET total=$TOTAL concurrency=$CONC rate=$RATE cps"

t0=$(date +%s)
sipp "$HOST:5060" -sf "$SC" -s "$TARGET" -au 9000 -ap ${ITXINFEI_CALLCENTER_SIP_PASSWORD} \
  -m "$TOTAL" -l "$CONC" -r "$RATE" > /tmp/uac_load.log 2>&1 &
SPID=$!

sleep 3
echo "== 起压 3s 后通道 =="
docker exec asterisk asterisk -rx 'core show channels count' 2>&1

wait $SPID
rc=$?
t1=$(date +%s)
echo "== sipp 结束 rc=$rc 耗时 $((t1 - t0))s =="
grep -E 'Successful|Failed|Total Calls|Call Rate|Test Terminated' /tmp/uac_load.log | head -8
echo "== 结束通道 =="
docker exec asterisk asterisk -rx 'core show channels count' 2>&1
echo "== 本轮 CDR 统计 =="
docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" -N itxinfei_callcenter_asterisk -e "select count(*) total, sum(disposition='ANSWERED') answered, avg(billsec) avg_billsec from cdr where calldate >= now() - interval 10 minute" 2>/dev/null
