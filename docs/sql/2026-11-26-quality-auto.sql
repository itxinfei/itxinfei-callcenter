-- ============================================================
-- 录音质检：自动打分所需的后台设置表 + 质检来源标记
-- 设计原则：用哪家模型、开不开自动质检、署名、时长门槛、评分要求全部后台可改，不改代码
-- 执行：MySQL 8.4 / 库 smartaster
-- ============================================================

CREATE TABLE IF NOT EXISTS `call_quality_setting`
(
    `id`          bigint       NOT NULL COMMENT '主键',
    `enabled`     tinyint      NOT NULL DEFAULT 0 COMMENT '挂断后是否自动质检：1 是，0 否',
    `model_id`    bigint                DEFAULT NULL COMMENT '质检用模型（call_model.id），为空则只能手动选模型',
    `source`      varchar(16)  NOT NULL DEFAULT 'TEXT' COMMENT '文本来源：TEXT 对话文本，ASR 录音转写',
    `inspector`   varchar(64)           DEFAULT 'AI质检' COMMENT '自动质检署名',
    `prompt`      varchar(2000)         DEFAULT NULL COMMENT '评分要求，留空用内置默认',
    `min_seconds` int          NOT NULL DEFAULT 10 COMMENT '通话时长低于该秒数不自动质检',
    `tenant_code` varchar(6)   NOT NULL DEFAULT '000000' COMMENT '租户编码',
    `create_org`  bigint                DEFAULT NULL COMMENT '创建组织',
    `create_user` bigint       NOT NULL DEFAULT 1 COMMENT '创建人',
    `create_time` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_user` bigint                DEFAULT NULL COMMENT '更新人',
    `update_time` datetime              DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `delete_time` bigint       NOT NULL DEFAULT 0 COMMENT '删除时间',
    PRIMARY KEY (`id`),
    KEY `idx_quality_setting_tenant` (`tenant_code`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='录音质检设置';

-- 质检记录区分人工 / 自动，历史数据按人工处理
ALTER TABLE `call_quality_inspect`
    ADD COLUMN `source` tinyint NOT NULL DEFAULT 1 COMMENT '质检来源：1 人工，2 自动' AFTER `level`;

-- 默认设置行：先不开启自动质检，模型留空，等后台选一个模型再打开
INSERT INTO `call_quality_setting` (`id`, `enabled`, `model_id`, `source`, `inspector`, `prompt`, `min_seconds`, `tenant_code`)
SELECT 115100000000000002, 0, NULL, 'TEXT', 'AI质检', NULL, 10, '000000'
WHERE NOT EXISTS (SELECT 1 FROM `call_quality_setting` WHERE `id` = 115100000000000002);
