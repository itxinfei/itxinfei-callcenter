-- 心飞呼叫 · 呼叫中心业务表（P0 第一批）
-- 约定：与 SmartCall 的 smartaster 库同库；软删统一 delete_time（0 为未删），租户统一 tenant_code。
-- 说明：call_seat / call_seat_skill / call_skill_group 为心飞新增，人工坐席在 SmartCall 原表中不存在。

SET NAMES utf8mb4;

-- ---------------------------------------------------------------
-- 人工坐席
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `call_seat` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `seat_no` varchar(32) NOT NULL COMMENT '工号，全局唯一',
  `name` varchar(64) NOT NULL COMMENT '姓名',
  `extension` varchar(32) DEFAULT NULL COMMENT '租户内逻辑分机号，坐席和客户看到的是这个号',
  `endpoint_id` varchar(80) DEFAULT NULL COMMENT 'Asterisk 物理端点 ID，由租户命名空间生成',
  `seat_type` tinyint NOT NULL DEFAULT 1 COMMENT '坐席类型 1:人工 2:手机坐席 3:网页坐席',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态 0:离线 1:空闲 2:通话中 3:小休 4:话后处理',
  `max_concurrent` int NOT NULL DEFAULT 1 COMMENT '最大并发通话数',
  `org_id` bigint DEFAULT NULL COMMENT '所属组织',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用 0:否 1:是',
  `tenant_code` varchar(6) NOT NULL DEFAULT '000000' COMMENT '租户编码',
  `create_org` bigint DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_user` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `delete_time` bigint NOT NULL DEFAULT 0 COMMENT '删除时间，0 为未删',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_seat_no` (`seat_no`, `tenant_code`),
  UNIQUE KEY `uk_seat_endpoint` (`endpoint_id`),
  KEY `idx_seat_status` (`status`),
  KEY `idx_seat_extension` (`extension`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='人工坐席';

-- ---------------------------------------------------------------
-- 坐席-技能关系
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `call_seat_skill` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `seat_id` bigint NOT NULL COMMENT '坐席ID',
  `skill_id` bigint NOT NULL COMMENT '技能组ID',
  `level` int NOT NULL DEFAULT 1 COMMENT '技能等级，1 最高（对应 Asterisk 队列 penalty，数值越小越优先）',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用',
  `tenant_code` varchar(6) NOT NULL DEFAULT '000000' COMMENT '租户编码',
  `create_org` bigint DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_user` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `delete_time` bigint NOT NULL DEFAULT 0 COMMENT '删除时间，0 为未删',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_seat_skill` (`seat_id`, `skill_id`),
  KEY `idx_skill_id` (`skill_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='坐席技能关系';

-- ---------------------------------------------------------------
-- 技能组（队列策略）
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `call_skill_group` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` varchar(128) NOT NULL COMMENT '技能组名称',
  `queue_name` varchar(64) DEFAULT NULL COMMENT '租户内逻辑队列名；Asterisk 物理队列名为 t{租户编码}_逻辑名，默认租户不加前缀',
  `strategy_type` tinyint NOT NULL DEFAULT 0 COMMENT '分配策略 0:随机 1:轮询 2:最长空闲 3:当天最少应答 4:最长话后时长',
  `full_busy_type` tinyint NOT NULL DEFAULT 0 COMMENT '全忙处理 0:排队 1:溢出 2:挂机',
  `overflow_type` tinyint NOT NULL DEFAULT 0 COMMENT '溢出策略 0:挂机 1:转IVR',
  `overflow_value` varchar(64) DEFAULT NULL COMMENT '溢出策略值，如 IVR 路由编码',
  `time_out` int DEFAULT NULL COMMENT '排队超时时间（秒）',
  `queue_length` int DEFAULT NULL COMMENT '最大排队人数',
  `queue_voice` bigint DEFAULT NULL COMMENT '排队音，call_voice_file.id',
  `agent_voice` bigint DEFAULT NULL COMMENT '转坐席提示音，call_voice_file.id',
  `description` varchar(255) DEFAULT NULL COMMENT '描述',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用',
  `tenant_code` varchar(6) NOT NULL DEFAULT '000000' COMMENT '租户编码',
  `create_org` bigint DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_user` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `delete_time` bigint NOT NULL DEFAULT 0 COMMENT '删除时间，0 为未删',
  PRIMARY KEY (`id`),
  KEY `idx_skill_queue` (`queue_name`),
  KEY `idx_skill_queue_tenant` (`queue_name`, `tenant_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='技能组与排队策略';

-- ---------------------------------------------------------------
-- 日程（路由按时段生效）
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `call_schedule` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` varchar(128) NOT NULL COMMENT '日程名称',
  `level` int NOT NULL DEFAULT 0 COMMENT '优先级 0-10',
  `type` tinyint NOT NULL DEFAULT 1 COMMENT '类型 0:指定时间 1:相对时间',
  `start_day` varchar(50) DEFAULT NULL COMMENT '开始日期',
  `end_day` varchar(50) DEFAULT NULL COMMENT '结束日期',
  `start_time` varchar(50) DEFAULT NULL COMMENT '开始时间',
  `end_time` varchar(50) DEFAULT NULL COMMENT '结束时间',
  `work_cycle` varchar(20) NOT NULL DEFAULT '1,2,3,4,5' COMMENT '生效周期，周一至周日用 1-7 表示',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用',
  `tenant_code` varchar(6) NOT NULL DEFAULT '000000' COMMENT '租户编码',
  `create_org` bigint DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_user` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `delete_time` bigint NOT NULL DEFAULT 0 COMMENT '删除时间，0 为未删',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='日程';

-- ---------------------------------------------------------------
-- 号码
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `call_number` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `phone` varchar(18) NOT NULL COMMENT '电话号码',
  `type` tinyint NOT NULL DEFAULT 1 COMMENT '号码类型 1:主叫显号 2:被叫显号',
  `area` varchar(64) DEFAULT NULL COMMENT '归属地',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用',
  `tenant_code` varchar(6) NOT NULL DEFAULT '000000' COMMENT '租户编码',
  `create_org` bigint DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_user` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `delete_time` bigint NOT NULL DEFAULT 0 COMMENT '删除时间，0 为未删',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_number_phone` (`phone`, `tenant_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='号码';

-- ---------------------------------------------------------------
-- 入站 DID 归属（一个号码只能属于一个租户、一个中继）
-- ---------------------------------------------------------------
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

-- ---------------------------------------------------------------
-- 号码池
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `call_number_pool` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` varchar(128) NOT NULL COMMENT '号码池名称',
  `type` tinyint NOT NULL DEFAULT 1 COMMENT '取号策略 1:随机 2:轮询',
  `description` varchar(255) DEFAULT NULL COMMENT '描述',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用',
  `tenant_code` varchar(6) NOT NULL DEFAULT '000000' COMMENT '租户编码',
  `create_org` bigint DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_user` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `delete_time` bigint NOT NULL DEFAULT 0 COMMENT '删除时间，0 为未删',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='号码池';

CREATE TABLE IF NOT EXISTS `call_number_pool_rel` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `pool_id` bigint NOT NULL COMMENT '号码池ID',
  `number_id` bigint NOT NULL COMMENT '号码ID',
  `weight` int NOT NULL DEFAULT 1 COMMENT '权重，随机策略下生效',
  `tenant_code` varchar(6) NOT NULL DEFAULT '000000' COMMENT '租户编码',
  `create_org` bigint DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_user` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `delete_time` bigint NOT NULL DEFAULT 0 COMMENT '删除时间，0 为未删',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pool_number` (`pool_id`, `number_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='号码池-号码关系';

-- ---------------------------------------------------------------
-- 号码池取号游标（轮询策略用，每池一行）
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `call_number_pool_cursor` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `pool_id` bigint NOT NULL COMMENT '号码池ID',
  `last_number_id` bigint NOT NULL DEFAULT 0 COMMENT '上次取到的号码ID，轮询从这里往后取',
  `tenant_code` varchar(6) NOT NULL DEFAULT '000000' COMMENT '租户编码',
  `create_org` bigint DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_user` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `delete_time` bigint NOT NULL DEFAULT 0 COMMENT '删除时间，0 为未删',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pool_cursor` (`pool_id`, `tenant_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='号码池取号游标';

-- ---------------------------------------------------------------
-- 语音文件
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `call_voice_file` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` varchar(128) NOT NULL COMMENT '文件名称',
  `file_id` bigint NOT NULL COMMENT '对象存储文件ID，对应 tb_resource_file',
  `duration` int DEFAULT NULL COMMENT '时长（毫秒）',
  `format` varchar(16) DEFAULT NULL COMMENT '格式，如 wav/mp3',
  `purpose` tinyint NOT NULL DEFAULT 0 COMMENT '用途 0:通用 1:排队音 2:转坐席音 3:IVR 放音',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用',
  `tenant_code` varchar(6) NOT NULL DEFAULT '000000' COMMENT '租户编码',
  `create_org` bigint DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_user` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `delete_time` bigint NOT NULL DEFAULT 0 COMMENT '删除时间，0 为未删',
  PRIMARY KEY (`id`),
  KEY `idx_voice_purpose` (`purpose`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='语音文件';

-- ---------------------------------------------------------------
-- 号码路由
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `call_route` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` varchar(128) NOT NULL COMMENT '路由名称',
  `route_num` varchar(128) NOT NULL COMMENT '路由号码，支持正则，如 010.* / 138[0-9]{8}',
  `type` tinyint NOT NULL DEFAULT 1 COMMENT '路由方向 1:呼入 2:呼出',
  `level` int NOT NULL DEFAULT 0 COMMENT '优先级 0-10，越大越先匹配',
  `schedule_id` bigint DEFAULT NULL COMMENT '生效日程，为空表示不限时间',
  `route_type` tinyint NOT NULL DEFAULT 4 COMMENT '目标类型 1:坐席 2:外呼 3:SIP 4:技能组 5:放音 6:IVR',
  `route_value` varchar(128) NOT NULL COMMENT '目标值：坐席ID/技能组ID/语音文件ID/中继名/SIP地址/IVR编码',
  `description` varchar(255) DEFAULT NULL COMMENT '描述',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用',
  `tenant_code` varchar(6) NOT NULL DEFAULT '000000' COMMENT '租户编码',
  `create_org` bigint DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_user` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `delete_time` bigint NOT NULL DEFAULT 0 COMMENT '删除时间，0 为未删',
  PRIMARY KEY (`id`),
  KEY `idx_route_match` (`type`, `enabled`, `level`),
  KEY `idx_route_schedule` (`schedule_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='号码路由';

-- ---------------------------------------------------------------
-- 线路中继
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `call_trunk` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` varchar(64) NOT NULL COMMENT '中继名称',
  `trunk_type` tinyint NOT NULL DEFAULT 3 COMMENT '用途 1:呼入 2:呼出 3:双向',
  `connect_type` tinyint NOT NULL DEFAULT 1 COMMENT '对接方式 1:IP对接 2:账号认证',
  `host` varchar(128) NOT NULL COMMENT '对端地址：IP/CIDR 或域名',
  `port` int NOT NULL DEFAULT 5060 COMMENT '对端端口',
  `transport` varchar(8) NOT NULL DEFAULT 'udp' COMMENT '传输协议 udp/tcp/tls',
  `line_number` varchar(32) DEFAULT NULL COMMENT '线路号码，写入 endpoint.callerid',
  `auth_username` varchar(64) DEFAULT NULL COMMENT '认证账号，账号认证方式必填',
  `auth_password` varchar(128) DEFAULT NULL COMMENT '认证密码，账号认证方式必填',
  `from_user` varchar(64) DEFAULT NULL COMMENT '出局 From 用户',
  `from_domain` varchar(128) DEFAULT NULL COMMENT '出局 From 域',
  `prefix` varchar(16) DEFAULT NULL COMMENT '被叫号码前缀',
  `add_zero` tinyint NOT NULL DEFAULT 0 COMMENT '外地号码是否补 0',
  `max_contacts` int NOT NULL DEFAULT 1 COMMENT '最大注册联系人数',
  `wait_answer_seconds` int NOT NULL DEFAULT 30 COMMENT '外呼等待接听秒数',
  `description` varchar(255) DEFAULT NULL COMMENT '描述',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用',
  `tenant_code` varchar(6) NOT NULL DEFAULT '000000' COMMENT '租户编码',
  `create_org` bigint DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_user` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `delete_time` bigint NOT NULL DEFAULT 0 COMMENT '删除时间，0 为未删',
  PRIMARY KEY (`id`),
  KEY `idx_trunk_enabled` (`enabled`, `trunk_type`),
  KEY `idx_trunk_host` (`host`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='线路中继';
