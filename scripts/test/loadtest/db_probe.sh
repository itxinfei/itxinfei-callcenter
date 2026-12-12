#!/usr/bin/env bash
# 探查 itxinfei_callcenter_asterisk 库的分机配置
D=itxinfei_callcenter_asterisk
Q(){ docker exec mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" -N -e "$1" 2>/dev/null; }

echo "== ps_endpoints 列 =="
Q "select column_name from information_schema.columns where table_schema='$D' and table_name='ps_endpoints' order by ordinal_position" | tr '\n' ' '
echo
echo "== 分机数量 =="
Q "select count(*) from \`$D\`.ps_endpoints"
echo "== 前 8 条 endpoint =="
Q "select id, aors, auth, context, disallow, allow from \`$D\`.ps_endpoints order by id limit 8"
echo "== 前 8 条 auth =="
Q "select id, auth_type, username, password from \`$D\`.ps_auths order by id limit 8"
echo "== 前 8 条 aor =="
Q "select id, default_expiry, max_contacts from \`$D\`.ps_aors order by id limit 8"
