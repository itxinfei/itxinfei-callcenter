#!/usr/bin/env bash
Q(){ docker exec -i mysql mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" -N "$1" -e "$2" 2>/dev/null; }
echo "== smartaster 里含 route/flow 的表 =="
Q smartaster "show tables like '%route%'"
Q smartaster "show tables like '%flow%'"
echo "== smartaster_asterisk 里含 route 的表 =="
Q smartaster_asterisk "show tables like '%route%'"
echo "== 可能的 DID 绑定表内容（前 10 行）=="
for t in ivr_call_route call_route did_route; do
  echo "--- $t ---"
  Q smartaster "select * from $t limit 5"
done
