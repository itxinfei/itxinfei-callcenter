# itxinfei-callcenter 中间件 Docker 部署

本目录用于隔离环境部署 itxinfei-callcenter 依赖的 MySQL 8.4.13 与 Redis 8.10.3。
192.168.20.88 的权威中间件栈统一由 `/opt/middleware` 管理，版本、端口以
`D:\MyCode\部署手册-中间件与数据.md` 为准；本编排不用于覆盖那套容器。

## 组件

| 组件 | 镜像 | 默认端口 | 说明 |
| --- | --- | --- | --- |
| MySQL | `mysql:8.4.13` | 3306 | 首次启动自动建库并导入 `sql/` 下的基础表、业务表、`sql/migrate/` 增量与 shedlock 锁表 |
| Redis | `redis:8.10.3` | 6379 | 开启密码、AOF、512MB `volatile-lru` |

## 真实部署状态（192.168.20.88）

```text
MySQL：/opt/middleware，mysql:8.4.13，0.0.0.0:3306
Redis：/opt/middleware，redis:8.10.3，0.0.0.0:6379
库：itxinfei_callcenter（58 表）、itxinfei_callcenter_asterisk（30 表）
账号：root / xf，密码 123456；业务统一用 xf
```

其余中间件由 `/opt/middleware` 主栈提供。当前 MongoDB/Kafka/Nginx 因 27017/9092/80 被占用，实际映射 `27018/9093/8089+8443`；Neo4j 尚未启动；RocketMQ 为 5.5.0，8088 Dashboard 未部署。

## 数据迁移记录（2026-11-24）

从本机 `127.0.0.1:3306` 全量迁移到虚拟机 `192.168.20.88:3306`：

- 停本地后端后做最终导出，`mysqldump --single-transaction --routines --triggers --events --hex-blob`
- 迁移完成时 58 + 30 张表逐表 `CHECKSUM TABLE` 与本地一致，差异 0
- 当前复核：`itxinfei_callcenter` 57/58 表一致，唯一差异是 `tb_core_user` 的 `last_login_time/login_count` 被登录更新；`itxinfei_callcenter_asterisk` 30/30 一致
- 核心数据：用户 10、坐席 7、IVR 路由 18
- 本地后端已切到虚拟机库启动，登录与 `but/code` 验证通过
- 临时 3307/6380 中间件容器已删除，只保留 `/opt/middleware`
- 本地备份目录：`D:\MyCode\itxinfei-callcenter\backup\mysql-migrate-20261124`（已被 `.gitignore` 忽略）

## 目录约定

```text
middleware/
├── docker-compose.yml
├── .env                  # 本机生成，不入库
├── conf/redis.conf
├── mysql/init/00-init-itxinfei-callcenter.sh
├── sql/                  # 从仓库 sql/ 同步，必须含 migrate/ 与 itxinfei-callcenter-db-shedlock-20261217.sql
└── data/                 # MySQL/Redis 持久化，不入库
```

## 首次部署

```bash
cd /home/itxinfei/itxinfei-callcenter-middleware
cp .env.example .env
vi .env                       # 至少修改 MYSQL_ROOT_PASSWORD、REDIS_PASSWORD
chmod 755 mysql/init/00-init-itxinfei-callcenter.sh
docker compose pull
docker compose up -d
docker compose ps
docker compose logs -f mysql
```

MySQL 首次初始化由 `mysql/init/00-init-itxinfei-callcenter.sh` 统一编排，依次覆盖四组：

1. 底座与业务表：`base/mysql_create_core.sql`、`base/mysql_callcenter_agent.sql`，以及 call-center / outbound-scheduler / tenant-* / did-tenant / queue-namespace / quality / missing-tables / tenant-data-audit 等；Asterisk 实时库单独导入 `base/mysql_asterisk.sql` 与 CDR 时间列脚本。
2. 历史批次业务表：dnc、call-summary、quality-sample、record-transcript、realtime-turn、webhook、monitor-ticket、outbound-line-pool、ticket-notify，以及 amd / outbound-recall-callback / outbound-line-concurrency 三个列增量（原先靠人工逐个执行，新环境必然缺，已并入）。
3. 权限闭环：call-center-perms → menu-pages → seat-schedule → menu-apis → tenant-admin-rbac。
4. 结构增量与锁表：`sql/migrate/V*.sql` 全部按文件名升序执行，再给两个库各建一份 `shedlock`。

任何一步失败都会当场退出（缺文件、语法错误、依赖表不存在都不会静默跳过），不允许半初始化状态。

基础 SQL 自身不含 `CREATE DATABASE` / `USE`（`cdr-time-columns.sql` 旧版写死的 `USE smartaster_asterisk;` 已移除），
因此初始化脚本显式指定 database，避免导错库；`mysql_asterisk.sql` 也不会被误导入业务库。

## 结构迁移（M3 批 5）

`sql/migrate/` 已并入上面的首次初始化，新部署不需要再手工跑一遍。`migrate.sh` 面向**存量库**：
按 sha256 记账（`schema_version`：version / applied_at / checksum / success），只补未应用的脚本，
已应用脚本被改动会报错退出而不是静默重跑：

```bash
MIGRATE_MYSQL_HOST=192.168.20.88 MIGRATE_MYSQL_PASSWORD=<root 口令> \
  bash scripts/deploy/migrate/migrate.sh

bash scripts/deploy/migrate/migrate.sh --list    # 查看 PENDING/APPLIED/FAILED/CHANGED
```

新库跑完初始化后再执行一次 `migrate.sh` 属预期动作：9 个脚本均幂等，重跑只登记不重复变更
（2027-01-02 本机实测：首次「执行 9」，复跑「执行 0，跳过 9」）。

约定：脚本放 `sql/migrate/V<日期>_<时间>__描述.sql`，按文件名升序执行。
双跑比对用 `scripts/deploy/migrate/compare-shadow.sh`。命名对照与详细规则见
`scripts/deploy/migrate/README.md`。

## 应用连接参数

后端 `application.yml` 默认指向 `192.168.20.88` + 默认端口，连接参数：

```bash
DB_MASTER_ADDRESS=192.168.20.88:3306
DB_MASTER_USERNAME=xf
DB_MASTER_PASSWORD=123456
DB_ASTERISK_ADDRESS=192.168.20.88:3306
DB_ASTERISK_USERNAME=xf
DB_ASTERISK_PASSWORD=123456
REDIS_HOST=192.168.20.88
REDIS_PORT=6379
REDIS_PASSWORD=123456
```

仓库根目录提供 `scripts/run-boot-vm.ps1`，从 `.env.vm` 读取上述连接参数并启动后端：

```powershell
# 首次或当前无进程
.\scripts\run-boot-vm.ps1

# 停掉旧 itxinfei-callcenter-boot 进程后重启
.\scripts\run-boot-vm.ps1 -Restart
```

## 运维命令

```bash
docker compose ps
docker compose logs --tail=100 mysql
docker compose exec mysql /usr/bin/mysql -uroot -p itxinfei_callcenter -e "show tables;"
docker compose exec redis redis-cli -a "$REDIS_PASSWORD" ping
docker compose restart
docker compose down            # 保留 data/
docker compose down -v         # 连数据卷一起删除，谨慎
```

## 注意

- 首次初始化失败后不能简单重启，需 `docker compose down` 后清空 `data/mysql` 再启动。
- 不要把 `.env` 和 `data/` 提交到 Git。
- 3306/6379 默认对宿主机所有网卡开放；生产环境应通过防火墙限制来源。
- Docker 服务被外部脚本重启时容器会短暂中断，`restart: unless-stopped` 会自动拉起；MySQL 需要约 30 秒恢复。
- Asterisk 不在本编排内，使用 `scripts/deploy/asterisk/docker-compose.yml` 单独部署。
