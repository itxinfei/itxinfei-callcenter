-- B5 平台租户：租户启停 + 平台操作审计
-- 可重复执行；业务库 smartaster

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'tb_core_tenant' AND COLUMN_NAME = 'enabled'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE tb_core_tenant ADD COLUMN enabled tinyint NOT NULL DEFAULT 1 COMMENT ''1启用 0停用'' AFTER license_key',
  'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS `call_platform_audit` (
  `id` bigint NOT NULL COMMENT '主键',
  `operator_id` bigint NOT NULL COMMENT '平台操作人ID',
  `operator_login` varchar(64) NOT NULL COMMENT '平台操作人登录名',
  `source_tenant` varchar(6) NOT NULL COMMENT '操作人来源租户',
  `target_tenant` varchar(6) NOT NULL COMMENT '目标租户',
  `action` varchar(32) NOT NULL COMMENT 'ENTER_TENANT/ENABLE_TENANT/DISABLE_TENANT/UPDATE_QUOTA',
  `reason` varchar(255) DEFAULT NULL COMMENT '操作原因',
  `detail` varchar(500) DEFAULT NULL COMMENT '补充说明',
  `token_fingerprint` varchar(64) DEFAULT NULL COMMENT '作用域令牌指纹，不存明文',
  `expire_time` datetime DEFAULT NULL COMMENT '作用域令牌过期时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `delete_time` bigint NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_platform_audit_target` (`target_tenant`, `create_time`),
  KEY `idx_platform_audit_operator` (`operator_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台租户操作审计';
