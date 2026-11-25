#!/usr/bin/env bash
SC=$HOME/loadtest/scenarios/uac_auth.xml
sipp 192.168.20.88:5060 -sf "$SC" -s 4000 -au 9000 -ap lt123456 -m 1 > /tmp/c5.log 2>&1
echo "sipp-rc=$?"
grep -E 'Successful|Failed|Call Length|Test Terminated' /tmp/c5.log | head -4
echo "== 末尾 =="
tail -6 /tmp/c5.log
echo "== 通道 =="
docker exec asterisk asterisk -rx 'core show channels count' 2>&1
echo "== 最近 CDR =="
docker exec -i mysql mysql -uroot -p123456 -N smartaster_asterisk -e "select calldate, src, dst, duration, billsec, disposition from cdr order by calldate desc limit 3" 2>/dev/null
