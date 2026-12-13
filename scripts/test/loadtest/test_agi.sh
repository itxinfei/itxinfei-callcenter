#!/usr/bin/env bash
SC=$HOME/loadtest/scenarios/uac_auth.xml
echo "== 88 -> 20.1:4573 连通性 =="
nc -zv -w 3 192.168.20.1 4573 2>&1 | head -2
echo "== 88 -> 20.1:8091 连通性 =="
nc -zv -w 3 192.168.20.1 8091 2>&1 | head -2

echo "== 呼叫 8000（走 outbound-dialer 的 AGI callout）=="
sipp 192.168.20.88:5060 -sf "$SC" -s 8000 -au 9000 -ap lt123456 -m 1 > /tmp/robot2.log 2>&1 &
PID=$!
sleep 6
docker exec asterisk asterisk -rx 'core show channels verbose' 2>&1 | head -8
wait $PID
echo "== sipp =="
grep -E 'Successful|Failed|Call Length' /tmp/robot2.log | head -3
echo "== asterisk 最近日志（AGI/AudioSocket）=="
docker exec asterisk tail -20 /var/log/asterisk/full 2>/dev/null | grep -Ei 'agi|audio|8000' | head -10
