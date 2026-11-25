#!/usr/bin/env bash
# 在 inbound-dialer 加一个 8888 测试号：显式 routeId -> AGI -> Java AI 流程（会建立 AudioSocket）
A() { docker exec asterisk asterisk -rx "$1" 2>&1; }
SC=$HOME/loadtest/scenarios/uac_trunk.xml

A 'dialplan remove extension 8888@inbound-dialer'
A 'dialplan add extension 8888,1,Set(routeId=101299731653000137) into inbound-dialer'
A 'dialplan add extension 8888,2,AGI(agi://192.168.20.1/call.agi?type=1&routeId=${routeId}) into inbound-dialer'
A 'dialplan add extension 8888,3,Hangup into inbound-dialer'
A 'dialplan show 8888@inbound-dialer'

echo "== 呼叫 8888，保持 20 秒 =="
sipp 192.168.20.88:5060 -sf "$SC" -s 8888 -au test -ap 123test -m 1 > /tmp/ai.log 2>&1 &
PID=$!
sleep 8
echo "== 通道 =="
A 'core show channels verbose' | head -6
echo "== 日志：AudioSocket / AGI =="
docker logs --tail 80 asterisk 2>&1 | grep -Ei 'AudioSocket|agi Script|Executing Application|routeId|8888' | tail -14
wait $PID
echo "== sipp =="
grep -E 'Successful|Failed|Call Length' /tmp/ai.log | head -3
