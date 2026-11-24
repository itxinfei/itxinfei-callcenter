# xfhj 中间件 Docker 部署

本目录用于单机部署 xfhj 依赖的 MySQL 8.4 与 Redis 7.4，适用于开发、联调和演示环境。
生产环境请替换密码、限制端口来源，并按需拆分数据卷与备份策略。

## 组件

| 组件 | 镜像 | 默认端口 | 说明 |
| --- | --- | --- | --- |
| MySQL | `mysql:8.4.11` | 3306 | 首次启动自动建库并导入 `sql/` 下的基础表与业务增量 |
| Redis | `redis:7.4-alpine` | 6379 | 开启密码、AOF、512MB `volatile-lru` |

> 192.168.20.88 上 3306/6379 已被另一套 `/opt/middleware` 占用，本套 xfhj 中间件实际映射为
> **3307/6380**。不要停止或修改 `mw-*` 容器。

## 真实部署状态（192.168.20.88）

```text
目录：/home/itxinfei/xfhj-middleware
MySQL：xfhj-mysql  0.0.0.0:3307 -> 3306   healthy
Redis：xfhj-redis  0.0.0.0:6380 -> 6379   healthy
库：smartaster（58 表）、smartaster_asterisk（30 表）
账号：root、业务账号 xfhj（仅两库权限），密码见虚拟机 `.env`
```

## 数据迁移记录（2026-11-24）

从本机 `127.0.0.1:3306` 全量迁移到虚拟机 `192.168.20.88:3307`：

- 停本地后端后做最终导出，`mysqldump --single-transaction --routines --triggers --events --hex-blob`
- 覆盖导入前已备份虚拟机原库：`backup/*-pre-migrate-20261124.sql.gz`
- 迁移后 58 + 30 张表逐表 `CHECKSUM TABLE` 与本地一致，差异 0
- 核心数据：用户 10、坐席 7、IVR 路由 18
- 本地后端已切到虚拟机库启动，登录与 `but/code` 验证通过
- 本地备份目录：`D:\MyCode\xfhj\backup\mysql-migrate-20261124`（已被 `.gitignore` 忽略）

## 目录约定

```text
middleware/
├── docker-compose.yml
├── .env                  # 本机生成，不入库
├── conf/redis.conf
├── mysql/init/00-init-xfhj.sh
├── sql/                  # 从仓库 sql/ 同步
└── data/                 # MySQL/Redis 持久化，不入库
```

## 首次部署

```bash
cd /home/itxinfei/xfhj-middleware
cp .env.example .env
vi .env                       # 至少修改 MYSQL_ROOT_PASSWORD、REDIS_PASSWORD
chmod 755 mysql/init/00-init-xfhj.sh
docker compose pull
docker compose up -d
docker compose ps
docker compose logs -f mysql
```

MySQL 首次初始化会依次执行：

1. `base/mysql_create_core.sql` → `smartaster`
2. `base/mysql_smartaster.sql` → `smartaster`
3. `base/mysql_asterisk.sql` → `smartaster_asterisk`
4. `xfhj-db-call-center.sql`
5. `xfhj-db-outbound-scheduler.sql`
6. `xfhj-db-tenant-namespace.sql`
7. `xfhj-db-did-tenant.sql`
8. `xfhj-db-tenant-platform.sql`
9. `xfhj-db-queue-namespace.sql`
10. `xfhj-db-quality.sql`
11. `xfhj-tenant-data-audit.sql`（只读审计）

基础 SQL 自身不含 `CREATE DATABASE` / `USE`，因此初始化脚本显式指定 database，避免
`mysql_asterisk.sql` 被错误导入 `smartaster`。

## 应用连接参数

后端 `application.yml` 默认指向 `127.0.0.1`，连接本套 VM 中间件时使用：

```bash
DB_MASTER_ADDRESS=192.168.20.88:3307
DB_MASTER_USERNAME=xfhj
DB_MASTER_PASSWORD=<MYSQL_ROOT_PASSWORD>
DB_ASTERISK_ADDRESS=192.168.20.88:3307
DB_ASTERISK_USERNAME=xfhj
DB_ASTERISK_PASSWORD=<MYSQL_ROOT_PASSWORD>
REDIS_HOST=192.168.20.88
REDIS_PORT=6380
REDIS_PASSWORD=<REDIS_PASSWORD>
```

仓库根目录提供 `scripts/run-boot-vm.ps1`，从 `.env.vm` 读取上述连接参数并启动后端：

```powershell
# 首次或当前无进程
.\scripts\run-boot-vm.ps1

# 停掉旧 xfhj-boot 进程后重启
.\scripts\run-boot-vm.ps1 -Restart
```

## 运维命令

```bash
docker compose ps
docker compose logs --tail=100 mysql
docker compose exec mysql mysql -uroot -p smartaster -e "show tables;"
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
