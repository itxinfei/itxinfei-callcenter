-- 模型 token 单价与单通成本核算
-- 单价由后台「模型管理」维护，元/千 token；未配置时保持 0，前端按「未配置」展示，不用估算值充数。

alter table call_model
    add column prompt_price_per_1k decimal(12, 6) not null default 0 comment '输入 token 千 token 单价（元）' after max_daily_seconds,
    add column completion_price_per_1k decimal(12, 6) not null default 0 comment '输出 token 千 token 单价（元）' after prompt_price_per_1k;

alter table call_info
    add column token_cost decimal(12, 4) not null default 0 comment '本通 token 成本（元）' after interrupt_count;

alter table realtime_usage_daily
    add column cost decimal(12, 4) not null default 0 comment '当日累计 token 成本（元）' after completion_tokens;
