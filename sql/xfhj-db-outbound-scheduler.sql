-- ---------------------------------------------------------------
-- 外呼调度器：任务启动标记
-- 依赖：先导入 SmartCall 基座的 mysql_smartaster.sql，已存在 ivr_out_task 表
-- 说明：auto_started 用来区分「定时任务从未启动」与「启动后被暂停」。
--       定时器只会拉起 auto_started = 0 的任务，暂停过的任务不会被下一个时间窗重新拉起。
-- ---------------------------------------------------------------
ALTER TABLE `ivr_out_task`
  ADD COLUMN `auto_started` tinyint NOT NULL DEFAULT 0
  COMMENT '是否已启动过：0-否 1-是（手动或定时启动都会置 1）'
  AFTER `status`;

-- 调度器每 5 秒按任务取号、每轮按任务统计拨打中数量；底表只有主键，必须补索引。
CREATE INDEX `idx_xfhj_out_task_timed`
  ON `ivr_out_task` (`status`, `start_way`, `auto_started`, `start_date`);

CREATE INDEX `idx_xfhj_out_call_task_status`
  ON `ivr_out_task_call` (`task_id`, `status`);

CREATE INDEX `idx_xfhj_out_call_status_time`
  ON `ivr_out_task_call` (`status`, `call_time`);

CREATE INDEX `idx_xfhj_out_call_linked`
  ON `ivr_out_task_call` (`linked_id`, `status`);
