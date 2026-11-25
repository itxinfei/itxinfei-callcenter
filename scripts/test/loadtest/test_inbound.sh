#!/usr/bin/env bash
# 模拟运营商呼入：以 trunk 88888888 身份呼叫，进 inbound-dialer -> call.agi?type=1 -> Java AI 会话
SC=$HOME/loadtest/scenarios/uac_trunk.xml
sipp 192.168.20.88:5060 -sf "$SC" -s 8000 -au test -ap 123test -m 1 > /tmp/inbound.log 2>&1 &
PID=$!
sleep 6
echo "== 通道 =="
docker exec asterisk asterisk -rx 'core show channels verbose' 2>&1 | head -5
echo "== asterisk 日志（AGI/AudioSocket）=="
docker logs --tail 60 asterisk 2>&1 | grep -Ei 'AudioSocket|agi|8000|88888888|Executing' | tail -12
wait $PID
echo "== sipp =="
grep -E 'Successful|Failed|Call Length' /tmp/inbound.log | head -3
