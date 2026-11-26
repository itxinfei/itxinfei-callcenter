-- 服务评价：租户级配置 + 单次评价记录
-- 执行库：smartaster（业务库）

CREATE TABLE IF NOT EXISTS `call_satisfaction_setting` (
    `id`                  bigint       NOT NULL COMMENT '主键',
    `mode`                tinyint      NOT NULL DEFAULT 1 COMMENT '1 五分制 2 两键制 3 关闭',
    `prompt_file`         varchar(255) DEFAULT '' COMMENT '提示音文件，Asterisk 可见路径且不带扩展名',
    `key_timeout_seconds` int          DEFAULT 5 COMMENT '等按键秒数',
    `repeat_times`        int          DEFAULT 1 COMMENT '未按键重播次数',
    `allow_comment`       tinyint      DEFAULT 0 COMMENT '是否再收语音留言',
    `enabled`             tinyint      DEFAULT 1 COMMENT '是否启用',
    `tenant_code`         varchar(32)  DEFAULT '000000' COMMENT '租户编码',
    `create_org`          bigint       DEFAULT NULL COMMENT '创建部门',
    `create_user`         bigint       DEFAULT NULL COMMENT '创建人',
    `create_time`         datetime     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_user`         bigint       DEFAULT NULL COMMENT '更新人',
    `update_time`         datetime     DEFAULT NULL COMMENT '更新时间',
    `delete_time`         datetime     DEFAULT NULL COMMENT '逻辑删除时间',
    PRIMARY KEY (`id`),
    KEY `idx_eval_setting_tenant` (`tenant_code`, `enabled`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '服务评价设置（租户级）';

CREATE TABLE IF NOT EXISTS `call_satisfaction` (
    `id`           bigint       NOT NULL COMMENT '主键',
    `call_id`      varchar(64)  DEFAULT '' COMMENT '通话 UniqueID',
    `phone`        varchar(32)  DEFAULT '' COMMENT '客户号码',
    `extension`    varchar(32)  DEFAULT '' COMMENT '接听分机或队列名',
    `mode`         tinyint      DEFAULT NULL COMMENT '本次使用的模式',
    `raw_key`      varchar(8)   DEFAULT '' COMMENT '客户按下的原始键',
    `score`        tinyint      DEFAULT NULL COMMENT '归一化分值 1-5；未评价为 NULL',
    `evaluated`    tinyint      DEFAULT 0 COMMENT '1 已评价 0 未评价',
    `channel_type` tinyint      DEFAULT 1 COMMENT '1 按键 2 短信 3 页面',
    `comment`      varchar(500) DEFAULT '' COMMENT '文字备注',
    `tenant_code`  varchar(32)  DEFAULT '000000' COMMENT '租户编码',
    `create_org`   bigint       DEFAULT NULL COMMENT '创建部门',
    `create_user`  bigint       DEFAULT NULL COMMENT '创建人',
    `create_time`  datetime     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_user`  bigint       DEFAULT NULL COMMENT '更新人',
    `update_time`  datetime     DEFAULT NULL COMMENT '更新时间',
    `delete_time`  datetime     DEFAULT NULL COMMENT '逻辑删除时间',
    PRIMARY KEY (`id`),
    KEY `idx_eval_call` (`call_id`),
    KEY `idx_eval_time` (`tenant_code`, `create_time`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '服务评价记录';

INSERT INTO `call_satisfaction_setting`
(`id`, `mode`, `prompt_file`, `key_timeout_seconds`, `repeat_times`, `allow_comment`, `enabled`, `tenant_code`)
SELECT 1, 1, '', 5, 1, 0, 1, '000000'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `call_satisfaction_setting` WHERE `tenant_code` = '000000');
