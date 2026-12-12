#!/usr/bin/env bash

# 测试话机口令我（不再写死）：export ITXINFEI_CALLCENTER_SIP_PASSWORD=... 后使用
: "${ITXINFEI_CALLCENTER_SIP_PASSWORD:?need ITXINFEI_CALLCENTER_SIP_PASSWORD}"

echo "== DB auth 9000 =="
docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" -N itxinfei_callcenter_asterisk -e "select id, username, password from ps_auths where id='9000'" 2>/dev/null

echo "== Asterisk auth 9000 =="
docker exec asterisk asterisk -rx "pjsip show auth 9000" 2>&1 | grep -Ei 'auth|username|scheme|realm' | head -10

echo "== sipsak 注册（带 -u）=="
sipsak -U -u 9000 -s sip:9000@192.168.20.88 -a ${ITXINFEI_CALLCENTER_SIP_PASSWORD} 2>&1 | tail -6

echo "== sipsak 注册（加 realm）=="
sipsak -U -u 9000 -r 5060 -s sip:9000@192.168.20.88 -a ${ITXINFEI_CALLCENTER_SIP_PASSWORD} 2>&1 | tail -4
