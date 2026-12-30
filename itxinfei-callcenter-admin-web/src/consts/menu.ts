import type { ModuleIconName } from './brand'

/** 一个可跳转的菜单项，path 即路由地址 */
export interface MenuLeaf {
  key: string
  title: string
  path: string
  /**
   * 可见性判据：后端 tb_core_function.code。
   * 为空表示登录即可见；有值则要求当前用户的授权菜单树里存在该编码。
   * 2026-12-07 起每个页面都在 tb_core_function 注册了 type=1 叶子（ITXINFEI_CALLCENTER_PAGE_* /
   * SYSTEM_*），后台「菜单权限」页可按页授权与隐藏，侧栏与后台同一份数据。
   */
  perm?: string
}

/**
 * 一级分组：只有两层——分组 → 页面。
 * - path 有值 = 直接跳转的单页入口（工作台、租户后台），不再挂子项
 * - items = 点开才展开的页面清单
 * 分组自身不挂 perm：可见性完全由叶子驱动，避免「分组码可见但叶子被收回」的错位。
 */
export interface MenuGroup {
  key: string
  title: string
  icon?: ModuleIconName
  path?: string
  /** 平台运营专属入口，普通租户看不到 */
  platformOnly?: boolean
  perm?: string
  items?: MenuLeaf[]
}

/**
 * 导航唯一数据源，与 tb_core_function 的 ITXINFEI_CALLCENTER_CALL_* 分组一一对应。
 * 结构按「业务动作」分组，不按后端模块分；单个分组最多 7 项（DESIGN.md §5）。
 */
export const menuTree: MenuGroup[] = [
  {
    key: 'dashboard',
    title: '工作台',
    icon: 'dashboard',
    path: '/dashboard',
    perm: 'ITXINFEI_CALLCENTER_PAGE_DASHBOARD'
  },
  {
    key: 'seatOps',
    title: '坐席与技能',
    icon: 'seat',
    items: [
      { key: 'seat', title: '坐席管理', path: '/calling/seat', perm: 'ITXINFEI_CALLCENTER_PAGE_SEAT' },
      { key: 'workbench', title: '坐席工作台', path: '/calling/workbench', perm: 'ITXINFEI_CALLCENTER_PAGE_WORKBENCH' },
      { key: 'skill', title: '技能组', path: '/calling/skill', perm: 'ITXINFEI_CALLCENTER_PAGE_SKILL' },
      { key: 'monitor', title: '实时监控', path: '/calling/monitor', perm: 'ITXINFEI_CALLCENTER_PAGE_MONITOR' },
      { key: 'wallboard', title: '实时大屏', path: '/calling/monitor-wallboard', perm: 'ITXINFEI_CALLCENTER_PAGE_WALLBOARD' },
      { key: 'seatSchedule', title: '坐席排班', path: '/calling/seat-schedule', perm: 'ITXINFEI_CALLCENTER_PAGE_SEAT_SCHEDULE' }
    ]
  },
  {
    key: 'resource',
    title: '线路与号码',
    icon: 'trunk',
    items: [
      { key: 'trunk', title: '线路管理', path: '/calling/trunk', perm: 'ITXINFEI_CALLCENTER_PAGE_TRUNK' },
      { key: 'lineProvider', title: '线路供应商', path: '/calling/line-provider', perm: 'ITXINFEI_CALLCENTER_PAGE_LINE_PROVIDER' },
      { key: 'number', title: '号码管理', path: '/calling/number', perm: 'ITXINFEI_CALLCENTER_PAGE_NUMBER' },
      { key: 'did', title: 'DID 归属', path: '/calling/did', perm: 'ITXINFEI_CALLCENTER_PAGE_DID' },
      { key: 'voice', title: '语音文件', path: '/calling/voice', perm: 'ITXINFEI_CALLCENTER_PAGE_VOICE' },
      { key: 'route', title: '路由管理', path: '/calling/route', perm: 'ITXINFEI_CALLCENTER_PAGE_ROUTE' }
    ]
  },
  {
    key: 'outbound',
    title: '外呼与触达',
    icon: 'outbound',
    items: [
      { key: 'outbound', title: '外呼任务', path: '/calling/outbound', perm: 'ITXINFEI_CALLCENTER_PAGE_OUTBOUND' },
      { key: 'dnc', title: '禁呼名单', path: '/calling/dnc', perm: 'ITXINFEI_CALLCENTER_PAGE_DNC' },
      { key: 'quietPeriod', title: '禁呼时段', path: '/calling/quiet-period', perm: 'ITXINFEI_CALLCENTER_PAGE_QUIET_PERIOD' },
      { key: 'interceptLog', title: '拦截记录', path: '/calling/intercept-log', perm: 'ITXINFEI_CALLCENTER_PAGE_INTERCEPT_LOG' },
      { key: 'schedule', title: '日程管理', path: '/calling/schedule', perm: 'ITXINFEI_CALLCENTER_PAGE_SCHEDULE' }
    ]
  },
  {
    key: 'record',
    title: '记录与报表',
    icon: 'cdr',
    items: [
      { key: 'cdr', title: '通话记录', path: '/calling/cdr', perm: 'ITXINFEI_CALLCENTER_PAGE_CDR' },
      { key: 'report', title: '通话报表', path: '/calling/report', perm: 'ITXINFEI_CALLCENTER_PAGE_CDR_REPORT' },
      { key: 'sla', title: '服务水平报表', path: '/calling/sla', perm: 'ITXINFEI_CALLCENTER_PAGE_SLA' },
      { key: 'worktime', title: '坐席工时', path: '/calling/worktime', perm: 'ITXINFEI_CALLCENTER_PAGE_WORKTIME' },
      { key: 'summary', title: '通话摘要', path: '/calling/summary', perm: 'ITXINFEI_CALLCENTER_PAGE_SUMMARY' },
      { key: 'billingRate', title: '费率配置', path: '/calling/billing-rate', perm: 'ITXINFEI_CALLCENTER_PAGE_BILLING_RATE' },
      { key: 'billingBudget', title: '月度预算', path: '/calling/billing-budget', perm: 'ITXINFEI_CALLCENTER_PAGE_BILLING_BUDGET' }
    ]
  },
  {
    key: 'quality',
    title: '质量与服务',
    icon: 'security',
    items: [
      { key: 'quality', title: '录音质检', path: '/calling/quality', perm: 'ITXINFEI_CALLCENTER_PAGE_QUALITY' },
      { key: 'quality-sample', title: '质检抽检', path: '/calling/quality-sample', perm: 'ITXINFEI_CALLCENTER_PAGE_QUALITY_SAMPLE' },
      { key: 'eval', title: '服务评价', path: '/calling/eval', perm: 'ITXINFEI_CALLCENTER_PAGE_EVAL' },
      { key: 'customer', title: '客户档案', path: '/calling/customer', perm: 'ITXINFEI_CALLCENTER_PAGE_CUSTOMER' },
      { key: 'ivrProfile', title: '用户画像', path: '/ivr/profile', perm: 'ITXINFEI_CALLCENTER_PAGE_AGENT_PROFILE' },
      { key: 'notify', title: '站内通知', path: '/calling/notify', perm: 'ITXINFEI_CALLCENTER_PAGE_NOTIFY' },
      { key: 'ticket', title: '工单', path: '/calling/ticket', perm: 'ITXINFEI_CALLCENTER_PAGE_TICKET' }
    ]
  },
  {
    key: 'ivr',
    title: 'IVR 编排',
    icon: 'route',
    items: [
      { key: 'ivrFlow', title: '流程管理', path: '/ivr/flow', perm: 'ITXINFEI_CALLCENTER_PAGE_IVR_FLOW' },
      { key: 'ivrSkill', title: '智能体技能', path: '/ivr/skill', perm: 'ITXINFEI_CALLCENTER_PAGE_AGENT_SKILL' },
      { key: 'ivrVariable', title: '智能体变量', path: '/ivr/variable', perm: 'ITXINFEI_CALLCENTER_PAGE_AGENT_VARIABLE' }
    ]
  },
  {
    key: 'agentAi',
    title: '智能体与 AI',
    icon: 'voice',
    items: [
      { key: 'ivrAgent', title: '智能体管理', path: '/ivr/agent', perm: 'ITXINFEI_CALLCENTER_PAGE_AGENT' },
      { key: 'ivrModel', title: '模型配置', path: '/ivr/model', perm: 'ITXINFEI_CALLCENTER_PAGE_MODEL' },
      { key: 'ivrKnowledge', title: '知识库', path: '/ivr/knowledge', perm: 'ITXINFEI_CALLCENTER_PAGE_KNOWLEDGE' },
      { key: 'ivrPrompt', title: 'AI 提示词', path: '/ivr/prompt', perm: 'ITXINFEI_CALLCENTER_PAGE_PROMPT' }
    ]
  },
  {
    key: 'org',
    title: '组织与账号',
    icon: 'agent',
    items: [
      { key: 'sysUser', title: '用户管理', path: '/system/user', perm: 'SYSTEM_USER' },
      { key: 'sysRole', title: '角色管理', path: '/system/role', perm: 'SYSTEM_ROLE' },
      { key: 'sysOrg', title: '组织机构', path: '/system/org', perm: 'SYSTEM_ORG' },
      { key: 'sysMenu', title: '菜单权限', path: '/system/menu', perm: 'SYSTEM_FUNCTION' }
    ]
  },
  {
    key: 'systemConfig',
    title: '系统配置',
    icon: 'settings',
    items: [
      { key: 'sysDict', title: '字典管理', path: '/system/dict', perm: 'SYSTEM_DICT' },
      { key: 'sysParam', title: '系统参数', path: '/system/param', perm: 'SYSTEM_PARAMS' },
      { key: 'sysMonitorSetting', title: '监控设置', path: '/system/monitor-setting', perm: 'SYSTEM_MONITOR_CONFIG' },
      { key: 'sysLog', title: '操作日志', path: '/system/log', perm: 'OPERATE_LOG' },
      { key: 'sysWebhook', title: '事件订阅', path: '/system/webhook', perm: 'SYSTEM_EVENT_SUBSCRIBE' }
    ]
  },
  {
    key: 'platform',
    title: '租户后台',
    icon: 'tenant',
    path: '/platform/tenant',
    platformOnly: true
  }
]

/** 取分组下的全部叶子 */
export function groupLeaves(group: MenuGroup): MenuLeaf[] {
  return group.items ?? []
}

/** 当前路由所在的叶子与分组，页头面包屑用它 */
export function findLeafByPath(path: string): MenuLeaf | undefined {
  return menuTree.flatMap(groupLeaves).find((leaf) => leaf.path === path)
}

export function findGroupByPath(path: string): MenuGroup | undefined {
  return menuTree.find((group) => group.path === path || groupLeaves(group).some((leaf) => leaf.path === path))
}

/** 全站菜单叶子，供面包屑、权限与检索复用 */
export const menuLeaves: MenuLeaf[] = menuTree.flatMap(groupLeaves)
