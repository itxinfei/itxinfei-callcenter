#!/usr/bin/env bash
D=itxinfei_callcenter_asterisk
Q(){ docker exec mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" -N -e "$1" 2>/dev/null; }

echo "== ps_endpoints NOT NULL 列 =="
Q "select column_name, column_default from information_schema.columns where table_schema='$D' and table_name='ps_endpoints' and is_nullable='NO' and column_key<>'PRI'"
echo "== ps_auths 全部列 =="
Q "select column_name, is_nullable from information_schema.columns where table_schema='$D' and table_name='ps_auths'"
echo "== ps_aors 全部列 =="
Q "select column_name, is_nullable from information_schema.columns where table_schema='$D' and table_name='ps_aors'"
echo "== ps_aors 现有行 =="
Q "select * from \`$D\`.ps_aors limit 5"
echo "== 1001 aors/auth 列值 =="
Q "select id, aors, auth, transport, context, direct_media, dtmf_mode, callerid, tenantid, business_type from \`$D\`.ps_endpoints where id='1001'"
