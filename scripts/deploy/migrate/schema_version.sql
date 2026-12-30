-- =============================================================
-- 轻量迁移版本表（M3 批 5 · M1，docs/74 §五 5.3，P-3 定稿方案 a）
-- 由 scripts/deploy/migrate/migrate.sh 首次运行时自动导入，也可手工执行。
-- 表本身幂等，可安全重复导入。
--
-- 字段口径：
--   version    迁移脚本文件名（不含 .sql），主键
--   applied_at 首次成功应用时间
--   checksum   脚本内容的 sha256（前 64 位），用于识别「已应用脚本被篡改」
--   success    1 成功 0 上次执行失败（失败可重跑，重跑成功后置 1）
-- =============================================================

CREATE TABLE IF NOT EXISTS `schema_version` (
  `version` varchar(128) NOT NULL COMMENT '迁移脚本文件名（不含 .sql）',
  `applied_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '首次成功应用时间',
  `checksum` char(64) NOT NULL COMMENT '脚本 sha256',
  `success` tinyint(1) NOT NULL DEFAULT 1 COMMENT '1成功 0上次失败',
  PRIMARY KEY (`version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据库结构迁移版本';
