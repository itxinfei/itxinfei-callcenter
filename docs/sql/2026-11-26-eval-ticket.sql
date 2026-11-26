-- 评价低分自动建单开关：默认关闭，避免评完一次分就冒出一堆工单
-- 执行库：smartaster（业务库）

ALTER TABLE `call_satisfaction_setting`
    ADD COLUMN `auto_ticket_on_low` tinyint DEFAULT 0 COMMENT '低分自动建单：1 开 0 关' AFTER `allow_comment`;
