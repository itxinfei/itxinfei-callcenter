#!/bin/bash
set -euo pipefail

MYSQL_CLI=(mysql --protocol=socket -uroot "-p${MYSQL_ROOT_PASSWORD}")

echo "[xfhj-init] 创建业务库"
"${MYSQL_CLI[@]}" <<'SQL'
CREATE DATABASE IF NOT EXISTS `smartaster`
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS `smartaster_asterisk`
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
SQL

run_sql() {
  local database="$1"
  local file="$2"
  echo "[xfhj-init] ${database} <= ${file}"
  "${MYSQL_CLI[@]}" "${database}" < "${file}"
}

# 底座：核心权限表 + SmartCall 业务表
run_sql smartaster /sql/base/mysql_create_core.sql
run_sql smartaster /sql/base/mysql_smartaster.sql
# Asterisk 实时库必须单独指定 database，脚本自身不含 USE
run_sql smartaster_asterisk /sql/base/mysql_asterisk.sql
run_sql smartaster_asterisk /sql/xfhj-db-cdr-time-columns.sql

# xfhj 业务增量，按外键与数据依赖顺序执行
run_sql smartaster /sql/xfhj-db-call-center.sql
run_sql smartaster /sql/xfhj-db-outbound-scheduler.sql
run_sql smartaster /sql/xfhj-db-tenant-namespace.sql
run_sql smartaster /sql/xfhj-db-did-tenant.sql
run_sql smartaster /sql/xfhj-db-tenant-platform.sql
run_sql smartaster /sql/xfhj-db-queue-namespace.sql
run_sql smartaster /sql/xfhj-db-quality.sql
run_sql smartaster /sql/xfhj-tenant-data-audit.sql

echo "[xfhj-init] 初始化完成"
