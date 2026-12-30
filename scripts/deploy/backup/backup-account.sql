-- =============================================================================
-- itxinfei-callcenter 备份专用最小授权账号
--
-- 用途：只给 scripts/deploy/backup/backup-mysql.sh / restore-verify.sh 用。
-- 为什么单独建号：备份要做一致性快照并读取例程/触发器/事件，业务账号 xf 权限过大，
--                 一旦备份脚本被注入或误操作，影响面应尽可能小。
--
-- 执行方式（二选一）：
--   1) 部署时替换 __CHANGE_ME__ 后用 root 执行本文件；
--   2) 用环境变量生成临时口令，避免明文落文件：
--        BK_PWD=$(openssl rand -base64 24)
--        sed "s/__CHANGE_ME__/$BK_PWD/" backup-account.sql | mysql -uroot -p
--        然后把 BK_PWD 注入备份机的 BACKUP_MYSQL_PASSWORD。
--
-- 授权口径：
--   SELECT      读取数据与元数据
--   LOCK TABLES  非 InnoDB 表的一致性快照需要（纯 InnoDB + --single-transaction 可不给）
--   SHOW VIEW   导出视图定义
--   TRIGGER     导出触发器
--   EVENT       导出事件
-- 不给 INSERT/UPDATE/DELETE/DROP/ALTER，备份账号写不了业务数据。
-- =============================================================================

CREATE USER IF NOT EXISTS 'itxinfei_backup'@'%' IDENTIFIED BY '__CHANGE_ME__';

GRANT SELECT, LOCK TABLES, SHOW VIEW, TRIGGER, EVENT ON *.* TO 'itxinfei_backup'@'%';

FLUSH PRIVILEGES;

-- 核查（应只看到上述 5 项权限）：
-- SHOW GRANTS FOR 'itxinfei_backup'@'%';
--
-- 撤销（需要时手工执行）：
-- DROP USER 'itxinfei_backup'@'%';
