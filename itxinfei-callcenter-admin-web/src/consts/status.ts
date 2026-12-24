/**
 * 全站状态色板（唯一来源）
 * 绿 = 启用 / 在线 / 正常 / 成功
 * 蓝 = 进行中 / 通话中 / 处理中
 * 橙 = 待开始 / 待处理 / 待跟进
 * 灰 = 停用 / 离线 / 已结束 / 已归档
 * 红 = 失败 / 异常 / 危险动作
 * 改色只改这里，页面不要各写一套。
 */
export const XF_STATUS_COLOR = {
  active: 'green',
  running: 'blue',
  pending: 'orange',
  inactive: 'default',
  error: 'red'
} as const

/** 坐席状态：0 离线 / 1 空闲 / 2 通话中 / 3 小休 / 4 话后处理 */
export const SEAT_STATUS_COLOR: Record<number, string> = {
  0: XF_STATUS_COLOR.inactive,
  1: XF_STATUS_COLOR.active,
  2: XF_STATUS_COLOR.running,
  3: XF_STATUS_COLOR.pending,
  4: XF_STATUS_COLOR.pending
}

/** 外呼任务：0 未开始 / 1 进行中 / 2 已结束 */
export const OUTBOUND_STATUS_COLOR: Record<number, string> = {
  0: XF_STATUS_COLOR.pending,
  1: XF_STATUS_COLOR.running,
  2: XF_STATUS_COLOR.inactive
}

/** 外呼号码：0 未拨打 / 1 已拨打 / 2 拨打中 */
export const OUTBOUND_PHONE_STATUS_COLOR: Record<number, string> = {
  0: XF_STATUS_COLOR.pending,
  1: XF_STATUS_COLOR.inactive,
  2: XF_STATUS_COLOR.running
}

/** 启用 / 停用 这类二态开关的颜色 */
export function enabledTagColor(enabled?: boolean | number | null) {
  return enabled === false || enabled === 0 ? XF_STATUS_COLOR.inactive : XF_STATUS_COLOR.active
}

/**
 * 旧 antd 色板 -> Element Plus tag type（后端仍下发旧色名，映射收在这里）。
 * undefined = 走默认灰（el-tag 的默认形态），不额外传 type。
 */
export function xfTagType(color?: string | null): 'success' | 'warning' | 'danger' | 'primary' | 'info' | undefined {
  switch (color) {
    case 'green':
    case 'success':
      return 'success'
    case 'red':
    case 'error':
    case 'volcano':
      return 'danger'
    case 'orange':
    case 'warning':
      return 'warning'
    case 'blue':
    case 'processing':
    case 'geekblue':
      return 'primary'
    case 'purple':
    case 'cyan':
    case 'magenta':
      return 'info'
    default:
      return undefined
  }
}
