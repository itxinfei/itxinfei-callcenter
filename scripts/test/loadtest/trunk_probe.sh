#!/usr/bin/env bash
D=itxinfei_callcenter_asterisk
echo "== 中继/呼入端点 =="
docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" -N $D -e "select id, aors, auth, transport, context, business_type, tenantid from ps_endpoints where id like '%8888%' or context like '%inbound%'" 2>/dev/null
echo "== 对应 auth =="
docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" -N $D -e "select id, username, password from ps_auths where id like '%8888%'" 2>/dev/null
echo "== 对应 aor =="
docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" -N $D -e "select id, max_contacts from ps_aors where id like '%8888%'" 2>/dev/null
