#!/usr/bin/env bash

# 测试话机口令我（不再写死）：export ITXINFEI_CALLCENTER_SIP_PASSWORD=... 后使用
: "${ITXINFEI_CALLCENTER_SIP_PASSWORD:?need ITXINFEI_CALLCENTER_SIP_PASSWORD}"

D=itxinfei_callcenter_asterisk
echo "== 单条 insert 试错 =="
docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" $D <<'SQL'
INSERT INTO ps_endpoints (id,aors,auth,transport,context,disallow,allow,direct_media,dtmf_mode,callerid,business_type,tenantid,create_user,update_user)
VALUES ('9000','9000','9000','transport-udp','from-internal','all','ulaw,alaw','no','rfc4733','Load 9000 <9000>','test','loadtest',1,1);
SQL
echo "rc=$?"

echo "== auth =="
docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" $D <<'SQL'
INSERT INTO ps_auths (id,auth_type,username,password,create_user,update_user) VALUES ('9000','userpass','9000','${ITXINFEI_CALLCENTER_SIP_PASSWORD}',1,1);
SQL
echo "rc=$?"

echo "== aor =="
docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" $D <<'SQL'
INSERT INTO ps_aors (id,max_contacts,remove_existing,qualify_frequency,create_user,update_user) VALUES ('9000',5,'no',20,1,1);
SQL
echo "rc=$?"
