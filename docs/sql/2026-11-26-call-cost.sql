-- 通话成本与交互指标：token 用量、打断次数
-- 2026-11-26
--
-- call_info：每通电话的成本与交互明细，详情页直接展示
-- realtime_usage_daily：按智能体 + 自然日累加，供日报/成本核对
--
-- 说明：token 只取模型服务端上报的 usage，不本地估算；拿不到的协议保持 0，
--       前端按 0 展示为「—」，不伪装成真实值。

alter table call_info
    add column prompt_tokens     int not null default 0 comment '输入 token（模型侧上报）',
    add column completion_tokens int not null default 0 comment '输出 token（模型侧上报）',
    add column interrupt_count   int not null default 0 comment '客户打断机器人次数';

alter table realtime_usage_daily
    add column prompt_tokens     bigint not null default 0 comment '当日累计输入 token',
    add column completion_tokens bigint not null default 0 comment '当日累计输出 token';
