#!/usr/bin/env bash
echo "== transports in DB =="
docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" -N itxinfei_callcenter_asterisk -e "select id, protocol, bind from ps_transports" 2>/dev/null

echo "== transports in asterisk =="
docker exec asterisk asterisk -rx "pjsip show transports" 2>&1 | head -12

echo "== reload =="
docker exec asterisk asterisk -rx "pjsip reload" 2>&1 | head -3
sleep 2

echo "== endpoint 9000 =="
docker exec asterisk asterisk -rx "pjsip show endpoint 9000" 2>&1 | grep -Ei 'endpoint|aor|transport|auth|context|allow|contact' | head -14

echo "== 8001 对比（已存在分机）=="
docker exec asterisk asterisk -rx "pjsip show endpoint 1001" 2>&1 | grep -Ei 'endpoint|aor|transport|auth|context|allow' | head -8
