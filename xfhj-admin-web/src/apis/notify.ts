import request from '@/utils/request'
import type { Id, Pg } from './types'

/**
 * 站内通知。后端 call_notify 表已按幂等键防重，这里只做红点与列表消费。
 */
export interface NotifyItem {
  id: Id
  userId?: number
  /** 1 派单 2 组内待认领 3 已被认领 4 工单关闭 5 SLA 催办 */
  type?: number
  title?: string
  content?: string
  bizType?: string
  bizId?: number | string
  /** 0未读 1已读 */
  readStatus?: number
  readTime?: string
  createTime?: string
}

export const NOTIFY_TYPE_LABELS: Record<number, string> = {
  1: '派单',
  2: '待认领',
  3: '已被认领',
  4: '工单关闭',
  5: 'SLA 催办'
}

export const NOTIFY_TYPE_COLORS: Record<number, string> = {
  1: 'blue',
  2: 'gold',
  3: 'green',
  4: 'default',
  5: 'red'
}

/** 未读数，给顶栏红点用 */
export function getNotifyUnreadCount(userId?: Id) {
  return request.get<number>('/notify/unread-count', { params: { userId } })
}

export function pageNotify(params: {
  userId?: Id
  /** 0 未读 / 1 已读，留空查全部 */
  readStatus?: number
  pageNum?: number
  pageSize?: number
}) {
  return request.get<Pg<NotifyItem>>('/notify/page', { params })
}

export function readNotify(id: Id, userId?: Id) {
  return request.post<boolean>(`/notify/read/${id}`, null, { params: { userId } })
}

export function readAllNotify(userId?: Id) {
  return request.post<number>('/notify/read-all', null, { params: { userId } })
}
