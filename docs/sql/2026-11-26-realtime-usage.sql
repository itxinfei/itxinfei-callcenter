-- 实时通话额度日结表：把"今天已经用掉多少秒"落库，进程重启后仍能对账
-- 计数粒度：智能体 × 自然日，一智能体一天一行
CREATE TABLE IF NOT EXISTS `realtime_usage_daily` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `agent_id` bigint NOT NULL DEFAULT 0 COMMENT '智能体ID，0 表示未归属智能体的通话',
  `usage_date` date NOT NULL COMMENT '自然日（按服务端时区）',
  `seconds` bigint NOT NULL DEFAULT 0 COMMENT '当日累计通话秒数',
  `call_count` int NOT NULL DEFAULT 0 COMMENT '当日通话次数',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_agent_date` (`agent_id`, `usage_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='实时通话额度日结';

-- 回查
-- SELECT agent_id, usage_date, seconds, call_count, update_time FROM realtime_usage_daily ORDER BY usage_date DESC, agent_id;
