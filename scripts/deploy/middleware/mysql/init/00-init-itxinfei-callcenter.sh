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
  # 部署机的 ./sql 由内网 gitea 维护（公网仓不含 sql/），文件缺失必须当场失败：
  # 静默跳过会让新环境缺表，直到业务运行才暴露
  if [ ! -f "${file}" ]; then
    echo "[itxinfei-callcenter-init] 缺少 SQL 文件：${file}（请先把 sql/ 同步到本目录）" >&2
    exit 1
  fi
  echo "[itxinfei-callcenter-init] ${database} <= ${file}"
  "${MYSQL_CLI[@]}" "${database}" < "${file}"
}

# 底座：核心权限表 + AI 智能体业务表
run_sql itxinfei_callcenter /sql/base/mysql_create_core.sql
run_sql itxinfei_callcenter /sql/base/mysql_callcenter_agent.sql
# 行政区划基础数据（665,552 行）：实体 CoreCity 与 /core/city/** 直接读 tb_core_city，
# 缺表时接口报 "tb_core_city doesn't exist"（docs/60 记录过一次）。
# 文件由 sql/base/mysql_core_city_data.rar 解出；已去掉原脚本的 DROP TABLE 并改建表为
# IF NOT EXISTS、统一 LF，使初始化可重复执行。部署机需同时备好该 .sql（与 sql/ 同步口径一致）。
run_sql itxinfei_callcenter /sql/base/mysql_core_city_data.sql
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

# 历史批次业务表：这些脚本原先靠人工逐个执行，新环境不会有人记得，
# 而它们是业务代码与 migrate 增量的共同依赖（例：V20261229_1000__outbound_guard 需要 call_dnc），
# 缺表要到运行期才暴露。首次初始化一并补齐；脚本均为 CREATE IF NOT EXISTS / 幂等守卫，可重复执行。
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-dnc.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-call-summary.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-quality-sample.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-record-transcript.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-realtime-turn.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-webhook.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-monitor-ticket.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-outbound-line-pool.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-ticket-notify.sql
# 二轮补漏（2027-01-02）：以下三张同样「只在 dev 手工跑过、实体已在用」，新环境会缺表。
# 依据：与 dev 库逐表比对 + 逐个试跑验证（其余未编排脚本经试跑确认为 NOOP，已被底座吸收）。
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-quality-appeal-usage-daily-20261206.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-seat-state-log.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-tts-pregen.sql
# 列/索引增量（amd 原脚本无幂等守卫，已补 information_schema 判定，避免重跑报 1060）
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-call-center-amd.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-outbound-recall-callback.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-outbound-line-concurrency.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-skill-group-moh.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-outbound-pacing-switch.sql
# call_record_transcript.file_id 唯一键：原脚本索引名未加反引号，从未执行成功（详见脚本内注释）
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-transcript-file-unique-20261206.sql
# AI 运行期列二轮补漏：token 成本/重复话术/模型额度/接入协议/质检自动抽检，共 13 列 + 2 组种子。
# 这些列的 DDL 原在 docs/sql/（已随 docs 出库丢失），实体与 Mapper 却在用，新环境缺列会运行期报错。
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-ai-runtime-cols-20270102.sql

# 权限闭环：菜单/接口码 + 页面叶子 + 租户管理员 RBAC。
# 顺序说明：perms 先于 menu-pages（两者重叠 id 同内容，先删后插可重建）；
# seat-schedule / menu-apis 放 menu-pages 之后（menu-pages 清段已排除其 id，顺序不敏感，保守靠后）。
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-call-center-perms.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-menu-pages-20261207.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-seat-schedule.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-menu-apis-20261211.sql
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-tenant-admin-rbac.sql

# M3 及之后的增量结构：原设计是「初始化建底座 + 手工跑 migrate.sh 补增量」，
# 但新环境不会有人记得跑第二步，缺表要到业务运行才暴露。这里首次初始化直接补齐。
# 与 scripts/deploy/migrate/migrate.sh 的分工：本脚本负责新库一次成型；
# migrate.sh 负责存量库补齐、sha256 记账（schema_version）与双跑比对，两者不冲突。
for f in /sql/migrate/V*.sql; do
  [ -f "${f}" ] || {
    echo "[itxinfei-callcenter-init] 缺少增量脚本目录或目录为空：/sql/migrate/（V*.sql）" >&2
    exit 1
  }
  run_sql itxinfei_callcenter "${f}"
done

# call_intercept_log 由 V20261229_1000__outbound_guard 建表，审计列补丁必须排在 migrate 之后。
# 原脚本靠 catch 吞掉 Unknown column 报错，缺列时拦截审计表会静默全空，新环境必须一次建对。
run_sql itxinfei_callcenter /sql/itxinfei-callcenter-db-m3-c6-intercept-log-audit-cols-20261230.sql

# ShedLock 分布式锁表：log 服务用业务库；aster 服务主数据源由 Nacos 决定（可能为 asterisk 库）。
# 两库各建一份（CREATE TABLE IF NOT EXISTS，可重复执行），锁名各自独立、互不冲突。
run_sql itxinfei_callcenter          /sql/itxinfei-callcenter-db-shedlock-20261217.sql
run_sql itxinfei_callcenter_asterisk /sql/itxinfei-callcenter-db-shedlock-20261217.sql

echo "[itxinfei-callcenter-init] 初始化完成"
