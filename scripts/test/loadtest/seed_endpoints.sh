#!/usr/bin/env bash
# 在 Asterisk realtime 库里批量造测试分机（tenantid=loadtest，便于清理）
# 用法：seed_endpoints.sh [数量] [起始号] [密码] [--clean]
set -uo pipefail

D=itxinfei_callcenter_asterisk
N=${1:-200}
BASE=${2:-9000}
PASS=${3:?usage: seed_endpoints.sh <db> <user> <password>}
MYSQL="docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" -N $D"

echo "== aors 现状 =="
$MYSQL -e "select count(*) as aors_rows from ps_aors; select count(*) as contacts_rows from ps_contacts;" 2>/dev/null

if [ "${4:-}" = "--clean" ]; then
  echo "== 清理 loadtest 分机 =="
  # 不再用 2>/dev/null 吞错：DELETE 失败必须暴露，否则压测会跑在脏数据上
  if ! $MYSQL -e "delete from ps_endpoints where tenantid='loadtest'; delete from ps_auths where id between '$BASE' and '$((BASE+N-1))'; delete from ps_aors where id between '$BASE' and '$((BASE+N-1))';"; then
    echo "清理旧 loadtest 数据失败" >&2
    exit 1
  fi
  echo "剩余 loadtest endpoint: $($MYSQL -e "select count(*) from ps_endpoints where tenantid='loadtest'" 2>/dev/null)"
  exit 0
fi

echo "== 生成 SQL =="
{
  for i in $(seq 0 $((N-1))); do
    e=$((BASE+i))
    echo "DELETE FROM ps_aors WHERE id='$e';"
    echo "DELETE FROM ps_auths WHERE id='$e';"
    echo "DELETE FROM ps_endpoints WHERE id='$e';"
    echo "INSERT INTO ps_endpoints (id,aors,auth,transport,context,disallow,allow,direct_media,dtmf_mode,callerid,business_type,tenantid,create_user,update_user) VALUES ('$e','$e','$e','transport-udp','from-internal','all','ulaw,alaw','no','rfc4733','Load $e <$e>','attend','loadtest',1,1);"
    echo "INSERT INTO ps_auths (id,auth_type,username,password,create_user,update_user) VALUES ('$e','userpass','$e','$PASS',1,1);"
    echo "INSERT INTO ps_aors (id,max_contacts,remove_existing,qualify_frequency,create_user,update_user) VALUES ('$e',5,'no',20,1,1);"
  done
} > /tmp/seed.sql

echo "== 写入数据库 =="
docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" "$D" < /tmp/seed.sql 2>/dev/null
echo "写库返回码: $?"

echo "== 结果 =="
$MYSQL -e "select count(*) as loadtest_endpoints from ps_endpoints where tenantid='loadtest'; select id,aors,context from ps_endpoints where tenantid='loadtest' order by id limit 3;" 2>/dev/null

echo "== pjsip 侧确认 =="
docker exec asterisk asterisk -rx "pjsip show endpoint $BASE" 2>&1 | head -12
