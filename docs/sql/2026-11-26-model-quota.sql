-- 2026-11-26 模型级通话额度护栏
--
-- 背景：厂商侧对实时语音 API 没有"总额度封顶"开关，免费额度用完会自动转后付费。
-- 原先额度只能在智能体的 modelParams JSON 里配，运维要改 JSON 太容易写错，
-- 这里把两个上限提到模型维度，页面上直接填数字。
--
-- 优先级：call_model 列（本表） > 智能体 modelParams.maxCallSeconds/maxDailySeconds > 代码默认（300s / 1800s）
-- 语义：NULL = 继承下一级；0 = 明确不限（自建/内网模型才这么填）

ALTER TABLE call_model
    ADD COLUMN max_call_seconds  int NULL COMMENT '单通电话时长上限（秒），NULL 继承智能体/默认 300，0 不限' AFTER api_key,
    ADD COLUMN max_daily_seconds int NULL COMMENT '单日累计时长上限（秒），NULL 继承/默认 1800，0 不限' AFTER max_call_seconds;
