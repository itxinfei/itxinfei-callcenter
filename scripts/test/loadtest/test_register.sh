#!/usr/bin/env bash
echo "== DB auth 9000 =="
docker exec -i mysql mysql -uroot -p123456 -N smartaster_asterisk -e "select id, username, password from ps_auths where id='9000'" 2>/dev/null

echo "== Asterisk auth 9000 =="
docker exec asterisk asterisk -rx "pjsip show auth 9000" 2>&1 | grep -Ei 'auth|username|scheme|realm' | head -10

echo "== sipsak 注册（带 -u）=="
sipsak -U -u 9000 -s sip:9000@192.168.20.88 -a lt123456 2>&1 | tail -6

echo "== sipsak 注册（加 realm）=="
sipsak -U -u 9000 -r 5060 -s sip:9000@192.168.20.88 -a lt123456 2>&1 | tail -4
