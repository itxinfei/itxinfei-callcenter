-- =============================================================================
-- 呼叫中心后台「表格字段没数据」体检脚本
--
-- 用途：一次跑完，逐表输出「总行数 + 每个关键列的非空行数」，
--       哪张表是空表、哪一列全 NULL，一眼就看出来。
--
-- 用法（本机 Windows，MySQL 客户端在 Program Files 下）：
--   & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" `
--     --host=192.168.20.88 --user=root --password=123456 --database=smartaster `
--     --default-character-set=utf8mb4 --table `
--     --execute="source D:/MyCode/xfhj/docs/sql/2026-11-27-field-audit.sql"
--
-- 用法（88 上直接跑，避开 Windows 客户端）：
--   sshpass -p 123456 ssh itxinfei@192.168.20.88 \
--     "mysql -uroot -p123456 smartaster --default-character-set=utf8mb4 -t < /tmp/field-audit.sql"
--
-- 读法：
--   · 总行数 = 0              → 这张表压根没数据，页面自然是空的（去对应页面点「新增」）
--   · 总行数 > 0 但某列非空 = 0 → 存量数据没走 create()，或该列是后加的（需要补齐，见文档 24）
--   · 两边都一致             → 数据没问题，问题在前端/接口（按文档 24 的三步法继续查）
--
-- 说明：带逻辑删除的系统列（is_deleted / deleted）未参与过滤，统计的是物理行；
--       空串与 NULL 一并按「空」计算。
-- =============================================================================

SELECT '--- 坐席 call_seat ---' AS info;
SELECT COUNT(*) AS 总行数,
       SUM(name       IS NULL OR name       = '') AS 姓名空,
       SUM(extension  IS NULL OR extension  = '') AS 分机号空,
       SUM(seat_type  IS NULL)                    AS 坐席类型空,
       SUM(status     IS NULL)                    AS 状态空,
       SUM(max_concurrent IS NULL)                AS 最大并发空,
       SUM(user_id    IS NULL)                    AS 关联用户空,
       SUM(enabled    IS NULL)                    AS 启用标记空
FROM call_seat;

SELECT '--- 技能组 call_skill_group ---' AS info;
SELECT COUNT(*) AS 总行数,
       SUM(queue_name     IS NULL OR queue_name = '') AS 队列名空,
       SUM(strategy_type  IS NULL)                    AS 分配策略空,
       SUM(full_busy_type IS NULL)                    AS 全忙策略空,
       SUM(overflow_type  IS NULL)                    AS 溢出策略空,
       SUM(overflow_value IS NULL)                    AS 溢出值空,
       SUM(time_out       IS NULL)                    AS 振铃超时空,
       SUM(queue_length   IS NULL)                    AS 排队上限空,
       SUM(queue_voice    IS NULL OR queue_voice = '') AS 排队放音空,
       SUM(agent_voice    IS NULL OR agent_voice = '') AS 坐席放音空,
       SUM(level          IS NULL)                    AS 等级空,
       SUM(enabled        IS NULL)                    AS 启用标记空
FROM call_skill_group;

SELECT '--- 坐席技能关系 call_seat_skill ---' AS info;
SELECT COUNT(*) AS 总行数,
       SUM(seat_id  IS NULL) AS 坐席ID空,
       SUM(skill_id IS NULL) AS 技能组ID空,
       SUM(level    IS NULL) AS 等级空
FROM call_seat_skill;

SELECT '--- 中继 call_trunk ---' AS info;
SELECT COUNT(*) AS 总行数,
       SUM(trunk_type    IS NULL) AS 用途空,
       SUM(connect_type  IS NULL) AS 对接方式空,
       SUM(host          IS NULL OR host = '')           AS 对端地址空,
       SUM(port          IS NULL)                        AS 端口空,
       SUM(transport     IS NULL OR transport = '')      AS 传输协议空,
       SUM(line_number   IS NULL OR line_number = '')    AS 线路号码空,
       SUM(auth_username IS NULL OR auth_username = '')  AS 认证账号空,
       SUM(from_user     IS NULL OR from_user = '')      AS From用户空,
       SUM(from_domain   IS NULL OR from_domain = '')    AS From域空,
       SUM(prefix        IS NULL OR prefix = '')         AS 号码前缀空,
       SUM(max_contacts  IS NULL)                        AS 最大联系人空,
       SUM(wait_answer_seconds IS NULL)                  AS 外呼等待秒数空,
       SUM(enabled       IS NULL)                        AS 启用标记空
FROM call_trunk;

SELECT '--- 语音文件 call_voice_file ---' AS info;
SELECT COUNT(*) AS 总行数,
       SUM(name      IS NULL OR name = '')    AS 名称空,
       SUM(file_id   IS NULL OR file_id = '') AS 文件标识空,
       SUM(duration  IS NULL)                 AS 时长空,
       SUM(format    IS NULL OR format = '')  AS 格式空,
       SUM(purpose   IS NULL OR purpose = '') AS 用途空,
       SUM(enabled   IS NULL)                 AS 启用标记空
FROM call_voice_file;

SELECT '--- DID 号码 call_did ---' AS info;
SELECT COUNT(*) AS 总行数,
       SUM(phone    IS NULL OR phone = '') AS 号码空,
       SUM(trunk_id IS NULL)               AS 所属中继空,
       SUM(route_id IS NULL)               AS 绑定时段路由空,
       SUM(enabled  IS NULL)               AS 启用标记空
FROM call_did;

SELECT '--- 时段路由 call_route ---' AS info;
SELECT COUNT(*) AS 总行数,
       SUM(name        IS NULL OR name = '')         AS 名称空,
       SUM(route_num   IS NULL OR route_num = '')    AS 路由号码空,
       SUM(type        IS NULL OR type = '')         AS 类型空,
       SUM(level       IS NULL)                      AS 优先级空,
       SUM(schedule_id IS NULL)                      AS 时段ID空,
       SUM(route_type  IS NULL OR route_type = '')   AS 目标类型空,
       SUM(route_value IS NULL OR route_value = '')  AS 目标值空,
       SUM(enabled     IS NULL)                      AS 启用标记空
FROM call_route;

SELECT '--- 时段 call_schedule ---' AS info;
SELECT COUNT(*) AS 总行数,
       SUM(name       IS NULL OR name = '')        AS 名称空,
       SUM(level      IS NULL)                     AS 优先级空,
       SUM(type       IS NULL OR type = '')        AS 类型空,
       SUM(start_day  IS NULL)                     AS 开始日空,
       SUM(end_day    IS NULL)                     AS 结束日空,
       SUM(start_time IS NULL OR start_time = '')  AS 开始时间空,
       SUM(end_time   IS NULL OR end_time = '')    AS 结束时间空,
       SUM(work_cycle IS NULL OR work_cycle = '')  AS 生效周期空,
       SUM(enabled    IS NULL)                     AS 启用标记空
FROM call_schedule;

SELECT '--- 号码池 call_number_pool / 号码 / 关联 ---' AS info;
SELECT COUNT(*) AS 池行数, SUM(name IS NULL OR name = '') AS 名称空, SUM(type IS NULL) AS 类型空, SUM(enabled IS NULL) AS 启用标记空
FROM call_number_pool;
SELECT COUNT(*) AS 号码行数, SUM(phone IS NULL OR phone = '') AS 号码空, SUM(type IS NULL) AS 类型空, SUM(area IS NULL OR area = '') AS 归属地空
FROM call_number;
SELECT COUNT(*) AS 关联行数, SUM(pool_id IS NULL) AS 池ID空, SUM(number_id IS NULL) AS 号码ID空, SUM(weight IS NULL) AS 权重空
FROM call_number_pool_rel;

SELECT '--- 通话记录 call_info ---' AS info;
SELECT COUNT(*) AS 总行数,
       SUM(type           IS NULL) AS 呼叫类型空,
       SUM(phone          IS NULL OR phone = '')        AS 号码空,
       SUM(out_type       IS NULL)                      AS 呼出类型空,
       SUM(extension      IS NULL OR extension = '')    AS 分机空,
       SUM(channel_line   IS NULL OR channel_line = '') AS 线路空,
       SUM(channel_name   IS NULL OR channel_name = '') AS 通道名空,
       SUM(context        IS NULL OR context = '')      AS 上下文空,
       SUM(state          IS NULL)                      AS 状态空,
       SUM(hangup_state   IS NULL)                      AS 挂断状态空,
       SUM(hangup_cause   IS NULL OR hangup_cause = '') AS 挂断原因空,
       SUM(call_time      IS NULL)                      AS 呼叫时间空,
       SUM(ring_time      IS NULL)                      AS 响铃时间空,
       SUM(answer_time    IS NULL)                      AS 接听时间空,
       SUM(hangup_time    IS NULL)                      AS 挂断时间空,
       SUM(file_id        IS NULL OR file_id = '')      AS 录音空,
       SUM(token_cost     IS NULL)                      AS 模型费用空
FROM call_info;

SELECT '--- 转接链路 call_transfer_info ---' AS info;
SELECT COUNT(*) AS 总行数,
       SUM(extension   IS NULL OR extension = '') AS 分机空,
       SUM(queue       IS NULL OR queue = '')     AS 队列空,
       SUM(state       IS NULL)                   AS 状态空,
       SUM(ready_time  IS NULL)                   AS 准备转接时间空,
       SUM(ring_time   IS NULL)                   AS 响铃时间空,
       SUM(answer_time IS NULL)                   AS 接听时间空,
       SUM(hangup_time IS NULL)                   AS 挂断时间空
FROM call_transfer_info;

SELECT '--- 工单 call_ticket / 日志 ---' AS info;
SELECT COUNT(*) AS 总行数,
       SUM(ticket_no      IS NULL OR ticket_no = '')     AS 工单号空,
       SUM(title          IS NULL OR title = '')         AS 标题空,
       SUM(content        IS NULL OR content = '')       AS 内容空,
       SUM(phone          IS NULL OR phone = '')         AS 号码空,
       SUM(call_id        IS NULL)                       AS 关联通话空,
       SUM(source         IS NULL OR source = '')        AS 来源空,
       SUM(category       IS NULL OR category = '')      AS 分类空,
       SUM(priority       IS NULL)                       AS 优先级空,
       SUM(status         IS NULL)                       AS 状态空,
       SUM(assignee       IS NULL)                       AS 处理人空,
       SUM(assignee_group IS NULL)                       AS 处理组空,
       SUM(creator        IS NULL)                       AS 创建人空,
       SUM(deadline       IS NULL)                       AS 处理时限空
FROM call_ticket;
SELECT COUNT(*) AS 日志行数,
       SUM(ticket_id IS NULL) AS 工单ID空,
       SUM(action    IS NULL OR action = '') AS 动作空,
       SUM(operator  IS NULL) AS 操作人空
FROM call_ticket_log;

SELECT '--- 客户档案 call_customer ---' AS info;
SELECT COUNT(*) AS 总行数,
       SUM(phone   IS NULL OR phone = '')   AS 号码空,
       SUM(name    IS NULL OR name = '')    AS 姓名空,
       SUM(company IS NULL OR company = '') AS 公司空,
       SUM(tags    IS NULL OR tags = '')    AS 标签空,
       SUM(level   IS NULL OR level = '')   AS 等级空,
       SUM(source  IS NULL OR source = '')  AS 来源空,
       SUM(remark  IS NULL OR remark = '')  AS 备注空
FROM call_customer;

SELECT '--- 质检 call_quality_inspect ---' AS info;
SELECT COUNT(*) AS 总行数,
       SUM(call_id        IS NULL) AS 关联通话空,
       SUM(phone          IS NULL OR phone = '')      AS 号码空,
       SUM(extension      IS NULL OR extension = '')  AS 分机空,
       SUM(file_id        IS NULL OR file_id = '')    AS 录音空,
       SUM(score_service  IS NULL) AS 服务分空,
       SUM(score_business IS NULL) AS 业务分空,
       SUM(score_standard IS NULL) AS 规范分空,
       SUM(score_emotion  IS NULL) AS 情绪分空,
       SUM(score_record   IS NULL) AS 录音分空,
       SUM(total_score    IS NULL) AS 总分空,
       SUM(level          IS NULL) AS 等级空,
       SUM(source         IS NULL) AS 来源空,
       SUM(inspector      IS NULL OR inspector = '')  AS 质检员空
FROM call_quality_inspect;

SELECT '--- 满意度 call_satisfaction ---' AS info;
SELECT COUNT(*) AS 总行数,
       SUM(call_id    IS NULL)                    AS 关联通话空,
       SUM(phone      IS NULL OR phone = '')      AS 号码空,
       SUM(mode       IS NULL)                    AS 评价方式空,
       SUM(score      IS NULL)                    AS 评分空,
       SUM(evaluated  IS NULL)                    AS 是否已评空,
       SUM(channel_type IS NULL)                  AS 渠道空,
       SUM(comment    IS NULL OR comment = '')    AS 评价内容空
FROM call_satisfaction;

SELECT '--- 排队事件 call_queue_event ---' AS info;
SELECT COUNT(*) AS 总行数,
       SUM(call_id     IS NULL)                     AS 关联通话空,
       SUM(queue_name  IS NULL OR queue_name = '')  AS 队列空,
       SUM(event_type  IS NULL)                     AS 事件类型空,
       SUM(position    IS NULL)                     AS 排队位次空,
       SUM(wait_seconds IS NULL)                    AS 等待秒数空
FROM call_queue_event;

SELECT '--- 智能体 call_agent / 知识 / 技能 / 画像 ---' AS info;
SELECT COUNT(*) AS 智能体行数,
       SUM(name        IS NULL OR name = '')        AS 名称空,
       SUM(provider    IS NULL OR provider = '')    AS 厂商空,
       SUM(model_id    IS NULL)                     AS 模型ID空,
       SUM(voice       IS NULL OR voice = '')       AS 音色空,
       SUM(greeting    IS NULL OR greeting = '')    AS 开场白空,
       SUM(instructions IS NULL OR instructions = '') AS 提示词空,
       SUM(status      IS NULL)                     AS 状态空
FROM call_agent;
SELECT COUNT(*) AS 知识行数,
       SUM(agent_id     IS NULL)                    AS 智能体ID空,
       SUM(code         IS NULL OR code = '')       AS 编码空,
       SUM(name         IS NULL OR name = '')       AS 名称空,
       SUM(trigger_type IS NULL)                    AS 触发类型空,
       SUM(source       IS NULL OR source = '')     AS 来源空
FROM call_agent_knowledge;
SELECT COUNT(*) AS 技能行数,
       SUM(agent_id   IS NULL)                      AS 智能体ID空,
       SUM(skill_name IS NULL OR skill_name = '')   AS 技能名空,
       SUM(skill_code IS NULL OR skill_code = '')   AS 技能编码空,
       SUM(skill_type IS NULL)                      AS 技能类型空
FROM call_agent_skill;
SELECT COUNT(*) AS 画像行数,
       SUM(title IS NULL OR title = '') AS 画像标题空,
       SUM(name  IS NULL OR name = '')  AS 姓名占位符空
FROM call_agent_profile;

SELECT '--- 模型 / 变量 / 外呼任务 ---' AS info;
SELECT COUNT(*) AS 模型行数,
       SUM(name     IS NULL OR name = '')     AS 名称空,
       SUM(provider IS NULL OR provider = '') AS 厂商空,
       SUM(type     IS NULL OR type = '')     AS 类型空,
       SUM(protocol IS NULL OR protocol = '') AS 协议空,
       SUM(model    IS NULL OR model = '')    AS 模型标识空,
       SUM(url      IS NULL OR url = '')      AS 地址空,
       SUM(prompt_price_per1k     IS NULL)    AS 输入单价空,
       SUM(completion_price_per1k IS NULL)    AS 输出单价空
FROM call_model;
SELECT COUNT(*) AS 变量行数,
       SUM(name IS NULL OR name = '')    AS 名称空,
       SUM(url  IS NULL OR url = '')     AS 接口地址空,
       SUM(method IS NULL OR method = '') AS 请求方法空,
       SUM(status IS NULL)               AS 状态空
FROM call_variable;
SELECT COUNT(*) AS 任务行数,
       SUM(name      IS NULL OR name = '') AS 名称空,
       SUM(status    IS NULL)              AS 状态空,
       SUM(robot_num IS NULL OR robot_num = '') AS 机器人号码空,
       SUM(line_id   IS NULL)              AS 线路空
FROM ivr_out_task;
SELECT COUNT(*) AS 任务明细行数,
       SUM(task_id     IS NULL)                      AS 任务ID空,
       SUM(phone       IS NULL OR phone = '')        AS 号码空,
       SUM(status      IS NULL)                      AS 状态空,
       SUM(call_result IS NULL OR call_result = '')  AS 呼叫结果空,
       SUM(count       IS NULL)                      AS 呼叫次数空
FROM ivr_out_task_call;
