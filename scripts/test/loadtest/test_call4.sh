#!/usr/bin/env bash
SC=$HOME/loadtest/scenarios/uac_auth.xml
sipp 192.168.20.88:5060 -sf "$SC" -s 4000 -au 9000 -ap lt123456 -m 1 -d 3000 > /tmp/c4.log 2>&1
echo "sipp-rc=$?"
echo "== 结果行 =="
grep -E 'Successful|Failed|Call Length' /tmp/c4.log | head -4
echo "== 末尾 =="
tail -8 /tmp/c4.log
echo "== 通道 =="
docker exec asterisk asterisk -rx 'core show channels count' 2>&1
