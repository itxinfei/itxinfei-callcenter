import type { ModuleIconName } from './brand'

/** 一个可跳转的菜单项，path 即路由地址 */
export interface MenuLeaf {
  key: string
  title: string
  path: string
  /**
   * 可见性判据：后端 tb_core_function.code。
   * 为空表示登录即可见；有值则要求当前用户的授权菜单树里存在该编码。
   */
  perm?: string
}

/**
 * 一级分组：只有两层——分组 → 页面。
 * - path 有值 = 直接跳转的单页入口（工作台、租户后台），不再挂子项
 * - items = 点开才展开的页面清单
 */
export interface MenuGroup {
  key: string
  title: string
  icon?: ModuleIconName
  path?: string
  /** 平台运营专属入口，普通租户看不到 */
  platformOnly?: boolean
  /** 同 MenuLeaf.perm：分组自身需要授权时才显示 */
  perm?: string
  items?: MenuLeaf[]
}

/**
 * 导航唯一数据源。结构按「业务动作」分组，不按后端模块分：
 * 呼叫域 14 个页面拆成 坐席与技能 / 线路与号码 / 运营与数据 三个一级分组，
 * 每个分组直接挂页面，侧栏与面包屑都只有两级。
 */
export const menuTree: MenuGroup[] = [
  { key: 'dashboard', title: '工作台', icon: 'dashboard', path: '/dashboard' },
  {
    key: 'seatOps',
    title: '坐席与技能',
    icon: 'seat',
    perm: 'XFHJ_CALL_SEAT_OPS',
    items: [
      { key: 'seat', title: '坐席管理', path: '/calling/seat' },
      { key: 'workbench', title: '坐席工作台', path: '/calling/workbench' },
      { key: 'skill', title: '技能组', path: '/calling/skill' },
      { key: 'monitor', title: '实时监控', path: '/calling/monitor' },
      { key: 'wallboard', title: '实时大屏', path: '/calling/monitor-wallboard' }
    ]
  },
  {
    key: 'resource',
    title: '线路与号码',
    icon: 'trunk',
    perm: 'XFHJ_CALL_RESOURCE',
    items: [
      { key: 'trunk', title: '线路管理', path: '/calling/trunk' },
      { key: 'number', title: '号码管理', path: '/calling/number' },
      { key: 'did', title: 'DID 归属', path: '/calling/did' },
      { key: 'voice', title: '语音文件', path: '/calling/voice' },
      { key: 'route', title: '路由管理', path: '/calling/route' },
      { key: 'schedule', title: '日程管理', path: '/calling/schedule' }
    ]
  },
  {
    key: 'insight',
    title: '运营与数据',
    icon: 'cdr',
    perm: 'XFHJ_CALL_INSIGHT',
    items: [
      { key: 'outbound', title: '外呼任务', path: '/calling/outbound' },
      { key: 'dnc', title: '禁呼名单', path: '/calling/dnc' },
      { key: 'cdr', title: '通话记录', path: '/calling/cdr' },
      { key: 'report', title: '通话报表', path: '/calling/report' },
      { key: 'sla', title: '服务水平报表', path: '/calling/sla' },
      { key: 'worktime', title: '坐席工时', path: '/calling/worktime' },
      { key: 'summary', title: '通话摘要', path: '/calling/summary' },
      { key: 'quality', title: '录音质检', path: '/calling/quality' },
      { key: 'quality-sample', title: '质检抽检', path: '/calling/quality-sample' },
      { key: 'eval', title: '服务评价', path: '/calling/eval' },
      { key: 'ticket', title: '工单', path: '/calling/ticket' },
      { key: 'notify', title: '站内通知', path: '/calling/notify' },
      { key: 'customer', title: '客户档案', path: '/calling/customer' }
    ]
  },
  {
    key: 'ivr',
    title: 'IVR 编排',
    icon: 'agent',
    perm: 'XFHJ_CALL_IVR',
    items: [
      { key: 'ivrAgent', title: '智能体管理', path: '/ivr/agent' },
      { key: 'ivrFlow', title: '流程管理', path: '/ivr/flow' },
      { key: 'ivrSkill', title: '智能体技能', path: '/ivr/skill' },
      { key: 'ivrModel', title: '模型配置', path: '/ivr/model' },
      { key: 'ivrKnowledge', title: '知识库', path: '/ivr/knowledge' },
      { key: 'ivrVariable', title: '智能体变量', path: '/ivr/variable' },
      { key: 'ivrProfile', title: '用户画像', path: '/ivr/profile' },
      { key: 'ivrPrompt', title: 'AI 提示词', path: '/ivr/prompt' }
    ]
  },
  {
    key: 'system',
    title: '系统管理',
    icon: 'settings',
    items: [
      { key: 'sysUser', title: '用户管理', path: '/system/user', perm: 'SYSTEM_USER' },
      { key: 'sysRole', title: '角色管理', path: '/system/role', perm: 'SYSTEM_ROLE' },
      { key: 'sysMenu', title: '菜单权限', path: '/system/menu', perm: 'SYSTEM_FUNCTION' },
      { key: 'sysOrg', title: '组织机构', path: '/system/org', perm: 'SYSTEM_ORG' },
      { key: 'sysDict', title: '字典管理', path: '/system/dict', perm: 'SYSTEM_DICT' },
      { key: 'sysParam', title: '系统参数', path: '/system/param', perm: 'SYSTEM_PARAMS' },
      { key: 'sysMonitorSetting', title: '监控设置', path: '/system/monitor-setting', perm: 'MONITOR_SETTING' },
      { key: 'sysLog', title: '操作日志', path: '/system/log', perm: 'OPERATE_LOG' },
      { key: 'sysWebhook', title: '事件订阅', path: '/system/webhook' }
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
