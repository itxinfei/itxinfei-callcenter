#!/usr/bin/env bash
SC=$HOME/loadtest/scenarios/uac_auth.xml
sipp 192.168.20.88:5060 -sf "$SC" -s robot -au 9000 -ap lt123456 -m 1 > /tmp/robot.log 2>&1 &
PID=$!
sleep 5
echo "== 通道详情（看是否出现 AudioSocket）=="
docker exec asterisk asterisk -rx 'core show channels verbose' 2>&1 | head -6
echo "== 日志 =="
docker exec asterisk asterisk -rx 'core show channels count' 2>&1 | head -2
wait $PID
echo "== sipp 结果 =="
grep -E 'Successful|Failed|Call Length' /tmp/robot.log | head -4
