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

/** 时间列：同年只显示月日时分，跨年补年份，否则「01-01」会被读成今年 */
export function formatTime(value?: string) {
  if (!value) return '—'
  const d = dayjs(value)
  return d.year() === dayjs().year() ? d.format('MM-DD HH:mm') : d.format('YYYY-MM-DD HH:mm')
}

/**
 * 工单只存 assignee 用户 ID。
 * 优先映射成人名；用户表没覆盖到这条 ID 时显示「用户 8816」，
 * 不把整串雪花 ID 摊到列表里（会撑成两行，挤掉 SLA 列）。
 */
export function assigneeLabel(id: number | null | undefined, userNameMap: Record<number, string>) {
  if (!id) return ''
  const name = userNameMap[Number(id)]
  if (name) return name
  return `用户 ${String(id).slice(-4)}`
}
