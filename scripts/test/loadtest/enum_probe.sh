#!/usr/bin/env bash
docker exec -i mysql /usr/bin/mysql -uroot -p"${MYSQL_ROOT_PASSWORD:?need MYSQL_ROOT_PASSWORD}" -N itxinfei_callcenter_asterisk <<'SQL'
select column_type from information_schema.columns where table_schema='itxinfei_callcenter_asterisk' and table_name='ps_endpoints' and column_name='business_type';
select distinct business_type from ps_endpoints;
select distinct tenantid from ps_endpoints;
SQL
