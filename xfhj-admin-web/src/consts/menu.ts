import type { ModuleIconName } from './brand'

/** 一个可跳转的菜单项，path 即路由地址 */
export interface MenuLeaf {
  key: string
  title: string
  path: string
}

/** 分组内的分区（只在条目多的分组里用），例如 呼叫管理 拆成 3 段 */
export interface MenuSection {
  key: string
  title: string
  items: MenuLeaf[]
}

/**
 * 一级菜单分组：
 * - path 有值 = 直接跳转的单页入口（工作台、租户后台）
 * - sections / items = 点开才展开的分组
 */
export interface MenuGroup {
  key: string
  title: string
  icon?: ModuleIconName
  path?: string
  /** 平台运营专属入口，普通租户看不到 */
  platformOnly?: boolean
  sections?: MenuSection[]
  items?: MenuLeaf[]
}

/**
 * 导航唯一数据源。结构按「业务动作」分组，不按后端模块分：
 * 呼叫管理 14 个页面拆成 坐席与技能 / 线路与号码 / 运营与数据 三段。
 */
export const menuTree: MenuGroup[] = [
  { key: 'dashboard', title: '工作台', icon: 'dashboard', path: '/dashboard' },
  {
    key: 'calling',
    title: '呼叫管理',
    icon: 'seat',
    sections: [
      {
        key: 'seatOps',
        title: '坐席与技能',
        items: [
          { key: 'seat', title: '坐席管理', path: '/calling/seat' },
          { key: 'workbench', title: '坐席工作台', path: '/calling/workbench' },
          { key: 'skill', title: '技能组', path: '/calling/skill' },
          { key: 'monitor', title: '实时监控', path: '/calling/monitor' }
        ]
      },
      {
        key: 'resource',
        title: '线路与号码',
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
        items: [
          { key: 'outbound', title: '外呼任务', path: '/calling/outbound' },
          { key: 'cdr', title: '通话记录', path: '/calling/cdr' },
          { key: 'report', title: '通话报表', path: '/calling/report' },
          { key: 'quality', title: '录音质检', path: '/calling/quality' }
        ]
      }
    ]
  },
  {
    key: 'ivr',
    title: 'IVR 编排',
    icon: 'agent',
    items: [
      { key: 'ivrAgent', title: '智能体管理', path: '/ivr/agent' },
      { key: 'ivrFlow', title: '流程管理', path: '/ivr/flow' },
      { key: 'ivrSkill', title: '智能体技能', path: '/ivr/skill' },
      { key: 'ivrModel', title: '模型配置', path: '/ivr/model' },
      { key: 'ivrKnowledge', title: '知识库', path: '/ivr/knowledge' },
      { key: 'ivrVariable', title: '智能体变量', path: '/ivr/variable' },
      { key: 'ivrProfile', title: '用户画像', path: '/ivr/profile' }
    ]
  },
  {
    key: 'platform',
    title: '租户后台',
    icon: 'tenant',
    path: '/platform/tenant',
    platformOnly: true
  },
  {
    key: 'system',
    title: '系统管理',
    icon: 'settings',
    items: [
      { key: 'sysUser', title: '用户管理', path: '/system/user' },
      { key: 'sysRole', title: '角色管理', path: '/system/role' },
      { key: 'sysMenu', title: '菜单权限', path: '/system/menu' },
      { key: 'sysOrg', title: '组织机构', path: '/system/org' },
      { key: 'sysLog', title: '操作日志', path: '/system/log' }
    ]
  }
]

/** 取分组下的全部叶子（sections 与 items 两种写法都兼容） */
export function groupLeaves(group: MenuGroup): MenuLeaf[] {
  if (group.sections?.length) return group.sections.flatMap((section) => section.items)
  return group.items ?? []
}

/** 当前路由所在的叶子与分组，页头面包屑用它 */
export function findLeafByPath(path: string): MenuLeaf | undefined {
  return menuTree.flatMap(groupLeaves).find((leaf) => leaf.path === path)
}

export function findGroupByPath(path: string): MenuGroup | undefined {
  return menuTree.find((group) => group.path === path || groupLeaves(group).some((leaf) => leaf.path === path))
}

/** 全站菜单叶子，供设置页选择常用项 */
export const menuLeaves: MenuLeaf[] = menuTree.flatMap(groupLeaves)
