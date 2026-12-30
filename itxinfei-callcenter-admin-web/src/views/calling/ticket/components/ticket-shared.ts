import dayjs from 'dayjs'
import type { Ticket } from '@/apis/ticket'

/** 派单 / 处理 / 关闭 / 作废，页面与弹层共用的动作口径 */
export type ActionMode = 'assign' | 'handle' | 'close' | 'cancel'

/** 终态（已关闭 / 已作废）不再显示派单、处理、关闭等流转入口 */
export function isFinished(status?: number) {
  return status === 3 || status === 4
}

export function overdueOf(row: Ticket) {
  return !isFinished(row.status) && row.deadline ? dayjs(row.deadline).isBefore(dayjs()) : false
}

export function formatTime(value?: string) {
  return value ? dayjs(value).format('MM-DD HH:mm') : '—'
}

/** 工单只存 assignee 用户 ID，列表要显示人名：查不到就退回 #ID */
export function assigneeLabel(id: number | null | undefined, userNameMap: Record<number, string>) {
  if (!id) return ''
  return userNameMap[Number(id)] || `#${id}`
}
