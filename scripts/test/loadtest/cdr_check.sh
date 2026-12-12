#!/usr/bin/env bash
for d in itxinfei_callcenter itxinfei_callcenter_asterisk; do
  echo "== $d =="
  docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" -N "$d" -e "select count(*) as total, max(calldate) as latest from cdr" 2>/dev/null
  docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" -N "$d" -e "select calldate,src,dst,duration,billsec,disposition from cdr order by calldate desc limit 3" 2>/dev/null
done
echo "== 最近 5 分钟按 disposition 汇总 =="
docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" -N itxinfei_callcenter_asterisk -e "select disposition, count(*) from cdr where calldate >= now() - interval 10 minute group by disposition" 2>/dev/null
