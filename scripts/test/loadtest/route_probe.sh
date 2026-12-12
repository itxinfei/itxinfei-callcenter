#!/usr/bin/env bash
Q(){ docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" -N "$1" -e "$2" 2>/dev/null; }
echo "== itxinfei_callcenter 里含 route/flow 的表 =="
Q itxinfei_callcenter "show tables like '%route%'"
Q itxinfei_callcenter "show tables like '%flow%'"
echo "== itxinfei_callcenter_asterisk 里含 route 的表 =="
Q itxinfei_callcenter_asterisk "show tables like '%route%'"
echo "== 可能的 DID 绑定表内容（前 10 行）=="
for t in ivr_call_route call_route did_route; do
  echo "--- $t ---"
  Q itxinfei_callcenter "select * from $t limit 5"
done
