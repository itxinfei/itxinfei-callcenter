#!/usr/bin/env bash
SC=$HOME/loadtest/scenarios/uac_auth.xml
echo "== 呼叫 80000（5 位，走 outbound-dialer 的 AGI callout）=="
sipp 192.168.20.88:5060 -sf "$SC" -s 80000 -au 9000 -ap lt123456 -m 1 > /tmp/agi2.log 2>&1 &
PID=$!
sleep 6
echo "== 通道 =="
docker exec asterisk asterisk -rx 'core show channels verbose' 2>&1 | head -6
wait $PID
echo "== sipp =="
grep -E 'Successful|Failed|Call Length' /tmp/agi2.log | head -3
echo "== asterisk 容器日志尾部 =="
docker logs --tail 25 asterisk 2>&1 | grep -Ei 'agi|audio|80000|error|warn' | head -12
