-- 队列进出事件流水：排队时长、放弃率、服务水平的原始数据
-- 数据来源 AMI QueueCallerJoin / QueueCallerAbandon / QueueCallerLeave
-- 执行库：smartaster（业务库）

CREATE TABLE IF NOT EXISTS `call_queue_event` (
    `id`           bigint       NOT NULL COMMENT '主键',
    `call_id`      varchar(64)  DEFAULT '' COMMENT '整通电话 LinkedID',
    `queue_name`   varchar(64)  NOT NULL COMMENT 'Asterisk 物理队列名',
    `event_type`   varchar(16)  NOT NULL COMMENT 'join/answer/leave/abandon',
    `phone`        varchar(32)  DEFAULT '' COMMENT '客户号码',
    `position`     int          DEFAULT NULL COMMENT '队列排位',
    `wait_seconds` int          DEFAULT NULL COMMENT '已等待秒数',
    `tenant_code`  varchar(32)  DEFAULT '000000' COMMENT '租户编码',
    `create_org`   bigint       DEFAULT NULL COMMENT '创建部门',
    `create_user`  bigint       DEFAULT NULL COMMENT '创建人',
    `create_time`  datetime     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_user`  bigint       DEFAULT NULL COMMENT '更新人',
    `update_time`  datetime     DEFAULT NULL COMMENT '更新时间',
    `delete_time`  datetime     DEFAULT NULL COMMENT '逻辑删除时间',
    PRIMARY KEY (`id`),
    KEY `idx_queue_event_call` (`call_id`),
    KEY `idx_queue_event_queue_time` (`queue_name`, `create_time`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '队列进出事件流水';

-- 报表常用：某队列某天的进出明细与放弃情况
-- SELECT queue_name, event_type, COUNT(*) FROM call_queue_event
--  WHERE create_time BETWEEN ? AND ? GROUP BY queue_name, event_type;
