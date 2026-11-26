-- 客户档案：按号码建档，弹屏时补上"这是谁"
-- 执行库：smartaster（业务库）

CREATE TABLE IF NOT EXISTS `call_customer` (
    `id`          bigint       NOT NULL COMMENT '主键',
    `phone`       varchar(32)  NOT NULL COMMENT '客户号码（全号，唯一索引）',
    `name`        varchar(64)  DEFAULT '' COMMENT '客户姓名',
    `company`     varchar(128) DEFAULT '' COMMENT '所属公司',
    `tags`        varchar(255) DEFAULT '' COMMENT '标签，逗号分隔',
    `level`       tinyint      DEFAULT 1 COMMENT '等级 1 普通 2 重点 3 VIP',
    `remark`      varchar(500) DEFAULT '' COMMENT '备注',
    `source`      tinyint      DEFAULT 1 COMMENT '来源 1 手动建档',
    `tenant_code` varchar(32)  DEFAULT '000000' COMMENT '租户编码',
    `create_org`  bigint       DEFAULT NULL COMMENT '创建部门',
    `create_user` bigint       DEFAULT NULL COMMENT '创建人',
    `create_time` datetime     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_user` bigint       DEFAULT NULL COMMENT '更新人',
    `update_time` datetime     DEFAULT NULL COMMENT '更新时间',
    `delete_time` datetime     DEFAULT NULL COMMENT '逻辑删除时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_customer_phone` (`tenant_code`, `phone`),
    KEY `idx_customer_phone` (`phone`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '客户档案';
