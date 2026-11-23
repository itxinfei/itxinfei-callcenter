-- 心飞呼叫 · B3 队列租户命名空间迁移
-- 目标：call_skill_group.queue_name 改为“租户内逻辑队列名”，Asterisk 物理队列名由应用层生成：
--   默认租户 000000：queue_name
--   非默认租户      ：t{tenant_code}_{queue_name}
-- 本脚本可重复执行。
--
-- 说明：
-- 1. queue_name 的唯一性只在租户内成立，因此这里只加普通联合索引；
--    唯一性由 CallSkillGroupDao.existsQueueName 在租户内校验，Asterisk 侧再由
--    queues.name 主键兜底，跨租户物理名不会重复。
-- 2. 历史非默认租户的无前缀队列（例如 000001 的 tenant1_queue）不会在本脚本里直接改名；
--    应用启动后对相关技能组执行一次 POST /smart-aster/skill/{id}/sync，会创建
--    t{tenant_code}_ 物理队列并清理旧队列及旧成员。
-- 3. 执行后建议检查：SELECT queue_name, tenant_code, COUNT(*) FROM call_skill_group
--    GROUP BY queue_name, tenant_code HAVING COUNT(*) > 1;
--    存量重复数据（如 xf_seat_sync）不阻塞本脚本，但应走业务侧清理。

SET NAMES utf8mb4;

SET @idx_exists := (
  SELECT COUNT(1)
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'call_skill_group'
    AND index_name = 'idx_skill_queue_tenant'
);
SET @idx_sql := IF(
  @idx_exists = 0,
  'ALTER TABLE `call_skill_group` ADD INDEX `idx_skill_queue_tenant` (`queue_name`, `tenant_code`)',
  'SELECT ''idx_skill_queue_tenant already exists'''
);
PREPARE stmt FROM @idx_sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

ALTER TABLE `call_skill_group`
  MODIFY COLUMN `queue_name` varchar(64) DEFAULT NULL
  COMMENT '租户内逻辑队列名；Asterisk 物理队列名为 t{租户编码}_逻辑名，默认租户不加前缀';

SELECT
  table_name,
  index_name,
  GROUP_CONCAT(column_name ORDER BY seq_in_index) AS columns
FROM information_schema.statistics
WHERE table_schema = DATABASE()
  AND table_name = 'call_skill_group'
GROUP BY table_name, index_name;
