# 结构迁移（M3 批 5 · M1–M4）

轻量迁移器：按文件名升序执行增量 SQL，逐条记账到 `schema_version`。不引入
Flyway/Liquibase（P-3 定稿方案 a），与现有「SQL 脚本手工维护」的传统一致。

## 文件

| 文件 | 作用 |
| --- | --- |
| `schema_version.sql` | 版本表定义，由 `migrate.sh` 首次运行时自动导入 |
| `migrate.sh` | 执行器：排序、checksum 校验、执行、记账、续跑 |
| `compare-shadow.sh` | 双跑比对：关键表行数 + 内容校验和 + 金额列聚合 |
| `../../sql/migrate/*.sql` | 迁移脚本本体（`sql/` 整体不入库，随部署包分发） |

## 命名规范

```text
V<yyyyMMdd>_<HHmm>__<描述>.sql          # 正向迁移
V<yyyyMMdd>_<HHmm>__<描述>-rollback.sql  # 同名回滚脚本（可选，按需新增）
```

按文件名升序执行，因此前缀时间即顺序。回滚脚本被 `migrate.sh` 自动排除，
只由 `release/rollback.sh` 按清单人工确认执行。

### 现行脚本（迁移来源对照）

| 迁移文件 | 原文件（仍在 `sql/` 根的旧交付） |
| --- | --- |
| `V20261229_1000__outbound_guard.sql` | `itxinfei-callcenter-db-m3-guard-20261229.sql` |
| `V20261229_1100__billing_rate_budget.sql` | `itxinfei-callcenter-db-m3-c3-billing-20261229.sql` |
| `V20261229_1110__billing_menu.sql` | `itxinfei-callcenter-db-m3-c3-billing-pages-20261229.sql` |
| `V20261229_1200__export_audit.sql` | `itxinfei-callcenter-db-m3-c4-export-audit-20261229.sql` |
| `V20261229_1210__cdr_perms.sql` | `itxinfei-callcenter-db-m3-c4-perms-20261229.sql` |
| `V20261230_1000__call_info_channel_name.sql` | `itxinfei-callcenter-db-m3-c5-call-info-channel-name-20261230.sql` |
| `V20261230_1100__login_audit.sql` | 本次新增（存量库补 `tb_log_login` 与查询索引） |

## 常用命令

```bash
# 存量库升级（新部署在 docker compose up 之后也要跑一次，补齐 M3 增量）
MIGRATE_MYSQL_HOST=192.168.20.88 MIGRATE_MYSQL_PASSWORD=xxx \
  bash scripts/deploy/migrate/migrate.sh

bash scripts/deploy/migrate/migrate.sh --dry-run   # 只看将执行什么
bash scripts/deploy/migrate/migrate.sh --list      # 列出状态：PENDING/APPLIED/FAILED/CHANGED

# 双跑比对（影子库 vs 现网库；金额列格式为 表.列）
TABLES="call_line_rate call_bill_daily" \
MONEY="call_bill_daily.amount_fen" \
bash scripts/deploy/migrate/compare-shadow.sh --db1 itxinfei_callcenter_shadow --db2 itxinfei_callcenter
```

连接变量均可用 `MIGRATE_` / `COMPARE_` 前缀覆盖；密码走 `MYSQL_PWD`，不上命令行。

## 状态口径

`schema_version` 四字段：`version`（脚本名去 `.sql`）、`applied_at`（首次成功时间）、
`checksum`（脚本 sha256）、`success`（1 成功 / 0 上次失败）。

判定规则：已应用且 checksum 相同 → 跳过；已应用但 checksum 变了 → **报错退出**
（脚本被篡改，先人工核对）；记录 success=0 或从未应用 → 执行。执行失败记
success=0 并停止，修好后重跑可从未完成处续跑。

## 幂等要求（写新迁移脚本必须遵守）

`CREATE TABLE IF NOT EXISTS`；`INSERT ... ON DUPLICATE KEY UPDATE` 或
`INSERT ... SELECT ... WHERE NOT EXISTS`；改列/加索引前先查 `information_schema`
再用 `PREPARE` 执行（参考 `V20261229_1000__outbound_guard.sql`）。禁止
`DROP TABLE`、无条件 `DELETE` 后重插以外的破坏性写法。

## 限制

- `sql/` 在 `.gitignore` 内，迁移脚本不入库；部署机需从完整发布包取 `sql/` 目录。
- 只在宿主机执行（需 `mysql` 与 `sha256sum`，Git Bash / Linux 均可），不在 MySQL 容器内跑。
- 比对用的 `CHECKSUM TABLE` 对超大表较慢，量大时加 `QUICK=1`。
