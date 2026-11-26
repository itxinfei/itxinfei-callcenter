-- 轻量工单：通话关联的事项记录 + 流转日志
-- 执行库：smartaster（业务库）

CREATE TABLE IF NOT EXISTS `call_ticket` (
    `id`           bigint       NOT NULL COMMENT '主键',
    `ticket_no`    varchar(32)  NOT NULL COMMENT '工单号',
    `title`        varchar(120) NOT NULL COMMENT '标题',
    `content`      varchar(1000) DEFAULT '' COMMENT '问题描述',
    `phone`        varchar(32)  DEFAULT '' COMMENT '客户号码',
    `call_id`      varchar(64)  DEFAULT '' COMMENT '关联通话 UniqueID',
    `source`       tinyint      DEFAULT 1 COMMENT '1 来电弹屏 2 手动 3 通话记录',
    `category`     varchar(32)  DEFAULT '' COMMENT '工单分类',
    `priority`     tinyint      DEFAULT 2 COMMENT '1 低 2 中 3 高',
    `status`       tinyint      DEFAULT 1 COMMENT '1 待派 2 处理中 3 已关闭',
    `assignee`     bigint       DEFAULT NULL COMMENT '处理人',
    `creator`      bigint       DEFAULT NULL COMMENT '创建人',
    `deadline`     datetime     DEFAULT NULL COMMENT 'SLA 截止时间',
    `close_time`   datetime     DEFAULT NULL COMMENT '关闭时间',
    `close_remark` varchar(500) DEFAULT '' COMMENT '关闭说明',
    `tenant_code`  varchar(32)  DEFAULT '000000' COMMENT '租户编码',
    `create_org`   bigint       DEFAULT NULL COMMENT '创建部门',
    `create_user`  bigint       DEFAULT NULL COMMENT '创建人',
    `create_time`  datetime     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_user`  bigint       DEFAULT NULL COMMENT '更新人',
    `update_time`  datetime     DEFAULT NULL COMMENT '更新时间',
    `delete_time`  datetime     DEFAULT NULL COMMENT '逻辑删除时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_ticket_no` (`ticket_no`),
    KEY `idx_ticket_status` (`tenant_code`, `status`, `create_time`),
    KEY `idx_ticket_call` (`call_id`),
    KEY `idx_ticket_phone` (`phone`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '轻量工单';

CREATE TABLE IF NOT EXISTS `call_ticket_log` (
    `id`          bigint      NOT NULL COMMENT '主键',
    `ticket_id`   bigint      NOT NULL COMMENT '工单ID',
    `action`      varchar(16) NOT NULL COMMENT 'create/assign/handle/close/comment',
    `from_status` tinyint     DEFAULT NULL COMMENT '变更前状态',
    `to_status`   tinyint     DEFAULT NULL COMMENT '变更后状态',
    `operator`    bigint      DEFAULT NULL COMMENT '操作人',
    `remark`      varchar(500) DEFAULT '' COMMENT '操作说明',
    `tenant_code` varchar(32) DEFAULT '000000' COMMENT '租户编码',
    `create_org`  bigint      DEFAULT NULL COMMENT '创建部门',
    `create_user` bigint      DEFAULT NULL COMMENT '创建人',
    `create_time` datetime    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_user` bigint      DEFAULT NULL COMMENT '更新人',
    `update_time` datetime    DEFAULT NULL COMMENT '更新时间',
    `delete_time` datetime    DEFAULT NULL COMMENT '逻辑删除时间',
    PRIMARY KEY (`id`),
    KEY `idx_ticket_log_ticket` (`ticket_id`, `create_time`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '工单流转日志';
