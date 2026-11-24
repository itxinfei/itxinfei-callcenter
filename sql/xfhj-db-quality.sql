-- 心飞呼叫 · 录音质检 MVP
-- 在 smartaster 库执行；软删统一 delete_time（0 为未删），租户 tenant_code。
-- 评分项固定 5 项，每项 0-20 分，total_score 由服务端求和，level 由总分分档：1 优秀（>=90）、2 合格（70-89）、3 待改进（<70）。

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `call_quality_inspect` (
  `id` bigint NOT NULL COMMENT '主键',
  `call_id` bigint NOT NULL COMMENT '通话记录 ID，对应 call_info.id',
  `phone` varchar(20) DEFAULT NULL COMMENT '客户号码，质检时从 call_info 冗余',
  `extension` varchar(50) DEFAULT NULL COMMENT '分机号，质检时从 call_info 冗余',
  `call_time` datetime DEFAULT NULL COMMENT '通话时间，质检时从 call_info 冗余',
  `file_id` varchar(100) DEFAULT NULL COMMENT '录音文件 ID，质检时从 call_info 冗余',
  `score_service` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '服务态度 0-20',
  `score_business` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '业务准确 0-20',
  `score_standard` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '沟通规范 0-20',
  `score_emotion` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '情绪控制 0-20',
  `score_record` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '信息记录 0-20',
  `total_score` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '总分 0-100',
  `level` tinyint NOT NULL DEFAULT 2 COMMENT '等级 1:优秀 2:合格 3:待改进',
  `inspector` varchar(64) DEFAULT NULL COMMENT '质检人',
  `comment` varchar(999) DEFAULT NULL COMMENT '质检意见',
  `tenant_code` varchar(6) NOT NULL DEFAULT '000000' COMMENT '租户编码',
  `create_org` bigint DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_user` bigint DEFAULT NULL COMMENT '更新人',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `delete_time` bigint NOT NULL DEFAULT 0 COMMENT '删除时间，0 为未删',
  PRIMARY KEY (`id`),
  KEY `idx_quality_call` (`call_id`),
  KEY `idx_quality_level` (`level`),
  KEY `idx_quality_extension` (`extension`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '录音质检记录';
