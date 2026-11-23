-- ================================================================
-- B4 入站 DID 租户归属
-- 可重复执行；在业务库 smartaster 执行
-- 一个呼入号码只能属于一个租户、一个中继；phone 全局唯一
-- ================================================================

CREATE TABLE IF NOT EXISTS `call_did` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `phone` varchar(32) NOT NULL COMMENT '呼入号码（DID），全局唯一',
  `trunk_id` bigint NOT NULL COMMENT '所属中继ID，对应 call_trunk.id',
  `route_id` bigint DEFAULT NULL COMMENT '绑定呼入路由ID，对应 call_route.id；为空时按号码匹配旧路由',
  `description` varchar(255) DEFAULT NULL COMMENT '说明',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用',
  `tenant_code` varchar(6) NOT NULL DEFAULT '000000' COMMENT '租户编码',
  `create_org` bigint DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_user` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `delete_time` bigint NOT NULL DEFAULT 0 COMMENT '删除时间，0 为未删',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_did_phone` (`phone`, `delete_time`),
  KEY `idx_did_trunk` (`trunk_id`),
  KEY `idx_did_route` (`route_id`),
  KEY `idx_did_tenant` (`tenant_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='入站 DID 租户归属';

-- 存量 call_number.type=2 若曾作为入站号码，不会自动迁移：
-- 原表允许同一号码跨租户重复，无法无歧义地推断唯一归属，需人工确认后录入 call_did。
