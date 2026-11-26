-- 通话记录补「机器人重复话术」计数
-- 用途：念稿循环（模型每轮重念开场白、不接客户话）是实时语音最常见故障，
--       通话里按连续两轮相似度判定后计数，挂断随通话记录落库，后台详情可查、可筛选。
-- 库：smartaster（业务库），MySQL 8.4
-- 幂等：ADD COLUMN 前不判断，重复执行会报 Duplicate column name，可忽略。

ALTER TABLE `call_info`
    ADD COLUMN `repeat_count` int NULL DEFAULT 0 COMMENT '机器人重复话术次数（连续两轮几乎同话才计）' AFTER `token_cost`;

-- 排查最近通话的重复情况（按次数倒序，次数≥2 基本就是念稿循环）
-- SELECT id, phone, call_time, interrupt_count, repeat_count, prompt_tokens, completion_tokens, token_cost
-- FROM call_info WHERE repeat_count > 0 ORDER BY call_time DESC LIMIT 20;
