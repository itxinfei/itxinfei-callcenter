-- ===============================================================
-- 多租户分机命名空间迁移（B2）
-- 适用库：smartaster
-- 作用：call_seat 增加 endpoint_id，把「租户内逻辑分机号」和「Asterisk 物理端点」拆开。
-- 默认租户 000000 回填 endpoint_id = extension，保持历史端点和话机配置不变；
-- 非默认租户回填 t{tenantCode}_{extension}，避免两个租户都用 1001 时互相顶掉。
-- 脚本可重复执行。
-- ===============================================================

SET @schema_name = DATABASE();

-- 1. 增加 endpoint_id
SET @ddl = (
    SELECT IF(COUNT(*) = 0,
              'ALTER TABLE `call_seat` ADD COLUMN `endpoint_id` varchar(80) DEFAULT NULL COMMENT ''Asterisk 物理端点 ID，由租户命名空间生成'' AFTER `extension`',
              'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @schema_name
      AND TABLE_NAME = 'call_seat'
      AND COLUMN_NAME = 'endpoint_id'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 2. 回填历史数据：只处理还没写 endpoint_id 的行
UPDATE `call_seat`
SET `endpoint_id` = `extension`
WHERE `endpoint_id` IS NULL
  AND `extension` IS NOT NULL
  AND `tenant_code` = '000000';

UPDATE `call_seat`
SET `endpoint_id` = CONCAT('t', `tenant_code`, '_', `extension`)
WHERE `endpoint_id` IS NULL
  AND `extension` IS NOT NULL
  AND `tenant_code` <> '000000';

-- 3. 全局唯一索引：Asterisk ps_endpoints.id 全局唯一
SET @ddl = (
    SELECT IF(COUNT(*) = 0,
              'ALTER TABLE `call_seat` ADD UNIQUE KEY `uk_seat_endpoint` (`endpoint_id`)',
              'SELECT 1')
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = @schema_name
      AND TABLE_NAME = 'call_seat'
      AND INDEX_NAME = 'uk_seat_endpoint'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 4. 修正字段注释，明确 extension 是逻辑号
ALTER TABLE `call_seat`
    MODIFY COLUMN `extension` varchar(32) DEFAULT NULL COMMENT '租户内逻辑分机号，坐席和客户看到的是这个号';
