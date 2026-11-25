#!/usr/bin/env bash
docker exec -i mysql mysql -uroot -p123456 -N smartaster_asterisk <<'SQL'
select column_type from information_schema.columns where table_schema='smartaster_asterisk' and table_name='ps_endpoints' and column_name='business_type';
select distinct business_type from ps_endpoints;
select distinct tenantid from ps_endpoints;
SQL
