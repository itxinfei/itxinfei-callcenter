export interface MenuItem {
  key: string
  title: string
  path?: string
  icon?: string
  children?: MenuItem[]
}

/**
 * 本地静态菜单，先跑通路由与布局。
 * 后续接入 SmartCall 的 /core/menu（tb_core_function）后改为后端下发，
 * 结构保持不变即可平滑替换。
 */
export const menuTree: MenuItem[] = [
  { key: 'dashboard', title: '工作台', path: '/dashboard' },
  {
    key: 'calling',
    title: '呼叫管理',
    children: [
      { key: 'seat', title: '坐席管理', path: '/calling/seat' },
      { key: 'workbench', title: '坐席工作台', path: '/calling/workbench' },
      { key: 'monitor', title: '实时监控', path: '/calling/monitor' },
      { key: 'skill', title: '技能组', path: '/calling/skill' },
      { key: 'trunk', title: '线路管理', path: '/calling/trunk' },
      { key: 'number', title: '号码管理', path: '/calling/number' },
      { key: 'did', title: 'DID 归属', path: '/calling/did' },
      { key: 'voice', title: '语音文件', path: '/calling/voice' },
      { key: 'schedule', title: '日程管理', path: '/calling/schedule' },
      { key: 'route', title: '路由管理', path: '/calling/route' },
      { key: 'cdr', title: '通话记录', path: '/calling/cdr' },
      { key: 'report', title: '通话报表', path: '/calling/report' },
      { key: 'quality', title: '录音质检', path: '/calling/quality' },
      { key: 'outbound', title: '外呼任务', path: '/calling/outbound' }
    ]
  },
  {
    key: 'platform',
    title: '平台运营',
    children: [{ key: 'platformTenant', title: '租户后台', path: '/platform/tenant' }]
  },
  {
    key: 'ivr',
    title: 'IVR 编排',
    children: [
      { key: 'ivrAgent', title: '智能体管理', path: '/ivr/agent' },
      { key: 'ivrSkill', title: '智能体技能', path: '/ivr/skill' },
      { key: 'ivrFlow', title: '流程管理', path: '/ivr/flow' },
      { key: 'ivrModel', title: '模型配置', path: '/ivr/model' },
      { key: 'ivrKnowledge', title: '知识库', path: '/ivr/knowledge' },
      { key: 'ivrVariable', title: '智能体变量', path: '/ivr/variable' },
      { key: 'ivrProfile', title: '用户画像', path: '/ivr/profile' }
    ]
  },
  {
    key: 'system',
    title: '系统管理',
    children: [
      { key: 'sysUser', title: '用户管理', path: '/system/user' },
      { key: 'sysRole', title: '角色管理', path: '/system/role' },
      { key: 'sysMenu', title: '菜单权限', path: '/system/menu' },
      { key: 'sysOrg', title: '组织机构', path: '/system/org' },
      { key: 'sysLog', title: '操作日志', path: '/system/log' }
    ]
  }
]
