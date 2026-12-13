#!/bin/bash
set -euo pipefail

MYSQL_CLI=(mysql --protocol=socket -uroot "-p${MYSQL_ROOT_PASSWORD}")

echo "[itxinfei-callcenter-init] 创建业务库"
"${MYSQL_CLI[@]}" <<'SQL'
CREATE DATABASE IF NOT EXISTS `itxinfei_callcenter`
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS `itxinfei_callcenter_asterisk`
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
SQL

run_sql() {
  local database="$1"
  local file="$2"
  echo "[itxinfei-callcenter-init] ${database} <= ${file}"
  "${MYSQL_CLI[@]}" "${database}" < "${file}"
}

# 底座：核心权限表 + AI 智能体业务表
run_sql itxinfei_callcenter /sql/base/mysql_create_core.sql
run_sql itxinfei_callcenter /sql/base/mysql_callcenter_agent.sql
# Asterisk 实时库必须单独指定 database，脚本自身不含 USE
run_sql itxinfei_callcenter_asterisk /sql/base/mysql_asterisk.sql
run_sql itxinfei_callcenter_asterisk /sql/itxinfei-callcenter-db-cdr-time-columns.sql

# itxinfei-callcenter 业务增量，按外键与数据依赖顺序执行
# 先补从未落地的业务表，后续脚本的数据与实体依赖才有承载
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-missing-tables.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-call-center.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-outbound-scheduler.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-tenant-namespace.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-did-tenant.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-tenant-platform.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-queue-namespace.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-quality.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-tenant-data-audit.sql

# 权限闭环：菜单/接口码 + 页面叶子 + 租户管理员 RBAC。
# 顺序说明：perms 先于 menu-pages（两者重叠 id 同内容，先删后插可重建）；
# seat-schedule / menu-apis 放 menu-pages 之后（menu-pages 清段已排除其 id，顺序不敏感，保守靠后）。
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-call-center-perms.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-menu-pages-20261207.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-seat-schedule.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-menu-apis-20261211.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-tenant-admin-rbac.sql

echo "[itxinfei-callcenter-init] 初始化完成"
