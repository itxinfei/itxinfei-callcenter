-- 工单处理组：派单可以派人，也可以派给一个技能组，组里谁都能认领
-- 执行库：smartaster（业务库）

ALTER TABLE `call_ticket`
    ADD COLUMN `assignee_group` bigint DEFAULT NULL COMMENT '处理组（技能组ID），与 assignee 二选一' AFTER `assignee`;

ALTER TABLE `call_ticket`
    ADD KEY `idx_ticket_group` (`assignee_group`);
