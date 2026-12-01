-- =============================================================================
-- 心飞呼叫（xfhj-aster）功能权限初始化
--
-- 背景：xfhj-boot 的 AuthFilter 对非 root 用户按「登录时写入 redis 的 URL 白名单」
-- 做 AntPathMatcher 匹配，白名单来自 tb_core_function.url（按角色汇总）。
-- 原库只有旧 SmartCall 的菜单 URL（/call/attend/seat、/cdr/callInfo 等），
-- 新 aster 控制器（/seat/**、/route/**、/cdr/** ...）从未注册，
-- 导致任何租户管理员访问呼叫中心都是 403「请求未授权」。
--
-- 本脚本：
--   1. 注册一级分组菜单（type=1，仅用于后台「菜单权限」页维护，前端导航是静态的）；
--   2. 按控制器注册接口 function（type=2，url 用 Ant 通配 /**）；
--   3. 把接口授权给内置 ADMIN 角色（租户管理员）与 root。
--   /platform/tenant 是平台专属，只授 root（业务层 PlatformTenantServiceImpl.requirePlatform 会二次校验）。
--
-- 幂等：重复执行先按 code 前缀清理本脚本产生的 function 与对应角色授权。
-- 执行方式（内网测试库 smartaster）：
--   mysql -h192.168.20.88 -uroot -p smartaster < sql/xfhj-db-call-center-perms.sql
-- =============================================================================

SET NAMES utf8mb4;

-- -----------------------------------------------------------------------------
-- 1. 清理（仅限本脚本的 code 段，不动旧 SmartCall 数据）
-- -----------------------------------------------------------------------------
-- 按本脚本的 ID 段直接清理（不依赖 code 关联，避免上次失败留下的孤儿授权）
DELETE FROM tb_core_role_function
WHERE function_id BETWEEN 1795960000000000001 AND 1795960000000000999;

DELETE FROM tb_core_function
WHERE id BETWEEN 1795960000000000001 AND 1795960000000000999;

-- -----------------------------------------------------------------------------
-- 2. 一级分组菜单（type=1）
-- -----------------------------------------------------------------------------
INSERT INTO `tb_core_function`
(`id`, `client_id`, `function_name`, `alias`, `code`, `parent_id`, `url`, `route`,
 `function_type`, `is_hide`, `icon`, `target`, `sort`, `remark`, `moude_summary`, `operate_instruction`,
 `function_level`, `create_user`, `create_time`, `update_user`, `update_time`, `delete_time`, `create_org`, `ancestor_id`)
VALUES
(1795960000000000001, 1728752347702018048, 'menu.xfhj.callcenter', '心飞呼叫', 'XFHJ_CALL_CENTER', -1, '/xfhj-call-center', NULL,
 1, 0, 'carbon:phone-ip', '_self', 20, '心飞呼叫中心和 IVR 编排', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '-1'),
(1795960000000000002, 1728752347702018048, '坐席与技能', '坐席与技能', 'XFHJ_CALL_SEAT_OPS', 1795960000000000001, '/xfhj-call/seat-ops', NULL,
 1, 0, NULL, '_self', 0, NULL, NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000001,-1'),
(1795960000000000003, 1728752347702018048, '线路与号码', '线路与号码', 'XFHJ_CALL_RESOURCE', 1795960000000000001, '/xfhj-call/resource', NULL,
 1, 0, NULL, '_self', 1, NULL, NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000001,-1'),
(1795960000000000004, 1728752347702018048, '运营与数据', '运营与数据', 'XFHJ_CALL_INSIGHT', 1795960000000000001, '/xfhj-call/insight', NULL,
 1, 0, NULL, '_self', 2, NULL, NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000001,-1'),
(1795960000000000005, 1728752347702018048, 'IVR 编排', 'IVR 编排', 'XFHJ_CALL_IVR', 1795960000000000001, '/xfhj-call/ivr', NULL,
 1, 0, NULL, '_self', 3, NULL, NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000001,-1'),
(1795960000000000006, 1728752347702018048, '租户信息', '租户信息', 'XFHJ_CALL_TENANT', 1795960000000000001, '/xfhj-call/tenant', NULL,
 1, 0, NULL, '_self', 4, NULL, NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000001,-1');

-- -----------------------------------------------------------------------------
-- 3. 接口 function（type=2，url 为 Ant 通配，进入登录 URL 白名单）
--    坐席与技能
-- -----------------------------------------------------------------------------
INSERT INTO `tb_core_function`
(`id`, `client_id`, `function_name`, `alias`, `code`, `parent_id`, `url`, `route`,
 `function_type`, `is_hide`, `icon`, `target`, `sort`, `remark`, `moude_summary`, `operate_instruction`,
 `function_level`, `create_user`, `create_time`, `update_user`, `update_time`, `delete_time`, `create_org`, `ancestor_id`)
VALUES
(1795960000000000101, 1728752347702018048, '坐席接口', '坐席接口', 'XFHJ_CALL_SEAT_API', 1795960000000000002, '/seat/**', NULL,
 2, 0, NULL, '_self', 0, 'SeatController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000002,1795960000000000001,-1'),
(1795960000000000102, 1728752347702018048, '技能组接口', '技能组接口', 'XFHJ_CALL_SKILL_API', 1795960000000000002, '/skill/**', NULL,
 2, 0, NULL, '_self', 1, 'SkillGroupController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000002,1795960000000000001,-1'),
(1795960000000000103, 1728752347702018048, '实时监控接口', '实时监控接口', 'XFHJ_CALL_MONITOR_API', 1795960000000000002, '/monitor/**', NULL,
 2, 0, NULL, '_self', 2, 'CallMonitorController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000002,1795960000000000001,-1'),
(1795960000000000104, 1728752347702018048, '呼叫控制接口', '呼叫控制接口', 'XFHJ_CALL_CONTROL_API', 1795960000000000002, '/call-control/**', NULL,
 2, 0, NULL, '_self', 3, 'CallControlController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000002,1795960000000000001,-1'),
-- 线路与号码
(1795960000000000111, 1728752347702018048, '线路接口', '线路接口', 'XFHJ_CALL_TRUNK_API', 1795960000000000003, '/trunk/**', NULL,
 2, 0, NULL, '_self', 0, 'TrunkController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000003,1795960000000000001,-1'),
(1795960000000000112, 1728752347702018048, '号码接口', '号码接口', 'XFHJ_CALL_NUMBER_API', 1795960000000000003, '/number/**', NULL,
 2, 0, NULL, '_self', 1, 'NumberController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000003,1795960000000000001,-1'),
(1795960000000000113, 1728752347702018048, '号码池接口', '号码池接口', 'XFHJ_CALL_NUMBER_POOL_API', 1795960000000000003, '/number-pool/**', NULL,
 2, 0, NULL, '_self', 2, 'NumberPoolController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000003,1795960000000000001,-1'),
(1795960000000000114, 1728752347702018048, 'DID 接口', 'DID 接口', 'XFHJ_CALL_DID_API', 1795960000000000003, '/did/**', NULL,
 2, 0, NULL, '_self', 3, 'DidController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000003,1795960000000000001,-1'),
(1795960000000000115, 1728752347702018048, '语音文件接口', '语音文件接口', 'XFHJ_CALL_VOICE_API', 1795960000000000003, '/voice/**', NULL,
 2, 0, NULL, '_self', 4, 'VoiceFileController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000003,1795960000000000001,-1'),
(1795960000000000116, 1728752347702018048, '线路供应商接口', '线路供应商接口', 'XFHJ_CALL_LINE_PROVIDER_API', 1795960000000000003, '/line-provider/**', NULL,
 2, 0, NULL, '_self', 5, 'LineProviderController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000003,1795960000000000001,-1'),
(1795960000000000117, 1728752347702018048, '路由接口', '路由接口', 'XFHJ_CALL_ROUTE_API', 1795960000000000003, '/route/**', NULL,
 2, 0, NULL, '_self', 6, 'RouteController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000003,1795960000000000001,-1'),
(1795960000000000118, 1728752347702018048, '日程接口', '日程接口', 'XFHJ_CALL_SCHEDULE_API', 1795960000000000003, '/schedule/**', NULL,
 2, 0, NULL, '_self', 7, 'ScheduleController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000003,1795960000000000001,-1'),
-- 运营与数据
(1795960000000000121, 1728752347702018048, '外呼任务接口', '外呼任务接口', 'XFHJ_CALL_OUTBOUND_API', 1795960000000000004, '/outbound/**', NULL,
 2, 0, NULL, '_self', 0, 'OutboundTaskController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000004,1795960000000000001,-1'),
(1795960000000000122, 1728752347702018048, '通话记录接口', '通话记录接口', 'XFHJ_CALL_CDR_API', 1795960000000000004, '/cdr/**', NULL,
 2, 0, NULL, '_self', 1, 'CdrController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000004,1795960000000000001,-1'),
(1795960000000000123, 1728752347702018048, '录音接口', '录音接口', 'XFHJ_CALL_RECORD_API', 1795960000000000004, '/record/**', NULL,
 2, 0, NULL, '_self', 2, 'RecordController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000004,1795960000000000001,-1'),
(1795960000000000124, 1728752347702018048, '录音质检接口', '录音质检接口', 'XFHJ_CALL_QUALITY_API', 1795960000000000004, '/quality/**', NULL,
 2, 0, NULL, '_self', 3, 'CallQualityController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000004,1795960000000000001,-1'),
(1795960000000000125, 1728752347702018048, '服务评价接口', '服务评价接口', 'XFHJ_CALL_EVAL_API', 1795960000000000004, '/service-eval/**', NULL,
 2, 0, NULL, '_self', 4, 'ServiceEvalController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000004,1795960000000000001,-1'),
(1795960000000000126, 1728752347702018048, '工单接口', '工单接口', 'XFHJ_CALL_TICKET_API', 1795960000000000004, '/ticket/**', NULL,
 2, 0, NULL, '_self', 5, 'CallTicketController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000004,1795960000000000001,-1'),
(1795960000000000127, 1728752347702018048, '客户档案接口', '客户档案接口', 'XFHJ_CALL_CUSTOMER_API', 1795960000000000004, '/customer/**', NULL,
 2, 0, NULL, '_self', 6, 'CallCustomerController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000004,1795960000000000001,-1'),
(1795960000000000128, 1728752347702018048, '弹屏接口', '弹屏接口', 'XFHJ_CALL_SCREEN_POP_API', 1795960000000000004, '/screen-pop/**', NULL,
 2, 0, NULL, '_self', 7, 'ScreenPopController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000004,1795960000000000001,-1'),
-- IVR 编排
(1795960000000000131, 1728752347702018048, '智能体接口', '智能体接口', 'XFHJ_CALL_AGENT_API', 1795960000000000005, '/agent/**', NULL,
 2, 0, NULL, '_self', 0, 'AgentController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000005,1795960000000000001,-1'),
(1795960000000000132, 1728752347702018048, '智能体画像接口', '智能体画像接口', 'XFHJ_CALL_AGENT_PROFILE_API', 1795960000000000005, '/agent-profile/**', NULL,
 2, 0, NULL, '_self', 1, 'AgentProfileController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000005,1795960000000000001,-1'),
(1795960000000000133, 1728752347702018048, '智能体技能接口', '智能体技能接口', 'XFHJ_CALL_AGENT_SKILL_API', 1795960000000000005, '/agent-skill/**', NULL,
 2, 0, NULL, '_self', 2, 'AgentSkillController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000005,1795960000000000001,-1'),
(1795960000000000134, 1728752347702018048, '智能体变量接口', '智能体变量接口', 'XFHJ_CALL_AGENT_VARIABLE_API', 1795960000000000005, '/agent-variable/**', NULL,
 2, 0, NULL, '_self', 3, 'AgentVariableController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000005,1795960000000000001,-1'),
(1795960000000000135, 1728752347702018048, '知识库接口', '知识库接口', 'XFHJ_CALL_KNOWLEDGE_API', 1795960000000000005, '/knowledge/**', NULL,
 2, 0, NULL, '_self', 4, 'AgentKnowledgeController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000005,1795960000000000001,-1'),
(1795960000000000136, 1728752347702018048, '模型配置接口', '模型配置接口', 'XFHJ_CALL_MODEL_API', 1795960000000000005, '/model/**', NULL,
 2, 0, NULL, '_self', 5, 'ModelController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000005,1795960000000000001,-1'),
(1795960000000000137, 1728752347702018048, '流程编排接口', '流程编排接口', 'XFHJ_CALL_IVR_FLOW_API', 1795960000000000005, '/ivr-flow/**', NULL,
 2, 0, NULL, '_self', 6, 'IvrFlowController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000005,1795960000000000001,-1'),
-- 租户信息（当前租户，普通租户可用）
(1795960000000000141, 1728752347702018048, '当前租户接口', '当前租户接口', 'XFHJ_CALL_TENANT_API', 1795960000000000006, '/tenant/**', NULL,
 2, 0, NULL, '_self', 0, 'TenantInfoController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000006,1795960000000000001,-1'),
-- 平台租户后台（仅 root；业务层同样要求平台根角色）
(1795960000000000151, 1728752347702018048, '平台租户接口', '平台租户接口', 'XFHJ_CALL_PLATFORM_TENANT_API', 1795960000000000001, '/platform/tenant/**', NULL,
 2, 0, NULL, '_self', 9, 'PlatformTenantController', NULL, NULL,
 NULL, 1, NOW(), 1, NOW(), 0, NULL, '1795960000000000001,-1');

-- -----------------------------------------------------------------------------
-- 4. 角色授权
--    1728752872212316160 = ADMIN（默认租户管理员）
--    1                     = root（超级管理员）
--    平台租户接口只授 root。
-- -----------------------------------------------------------------------------
-- 主键用 function_id 加固定偏移派生，保证唯一且可重复执行
INSERT INTO `tb_core_role_function`
(`id`, `role_id`, `function_id`, `create_user`, `create_time`, `update_user`, `update_time`, `delete_time`, `create_org`)
SELECT f.id + 100000000000000, 1728752872212316160, f.id, 1, NOW(), 1, NOW(), 0, NULL
FROM tb_core_function f
WHERE f.code LIKE 'XFHJ\_CALL\_%'
  AND f.code <> 'XFHJ_CALL_PLATFORM_TENANT_API'
  AND NOT EXISTS (
    SELECT 1 FROM tb_core_role_function rf WHERE rf.role_id = 1728752872212316160 AND rf.function_id = f.id
  );

INSERT INTO `tb_core_role_function`
(`id`, `role_id`, `function_id`, `create_user`, `create_time`, `update_user`, `update_time`, `delete_time`, `create_org`)
SELECT f.id + 200000000000000, 1, f.id, 1, NOW(), 1, NOW(), 0, NULL
FROM tb_core_function f
WHERE f.code LIKE 'XFHJ\_CALL\_%'
  AND NOT EXISTS (
    SELECT 1 FROM tb_core_role_function rf WHERE rf.role_id = 1 AND rf.function_id = f.id
  );
