import request from '@/utils/request'
import type { Id, Pg } from './types'
import type { Customer } from './customer'

export interface Ticket {
  id: Id
  ticketNo: string
  title: string
  content?: string
  phone?: string
  callId?: string
  source?: number
  category?: string
  priority?: number
  status?: number
  assignee?: number
  /** 处理组（技能组ID），与 assignee 二选一 */
  assigneeGroup?: number
  creator?: number
  deadline?: string
  closeTime?: string
  closeRemark?: string
  createTime?: string
}

export interface TicketLog {
  id: Id
  ticketId: Id
  action: string
  fromStatus?: number
  toStatus?: number
  operator?: number
  remark?: string
  createTime?: string
}

export interface TicketDetail {
  ticket: Ticket
  logs: TicketLog[]
  /** 关联客户档案，未挂档案时为空 */
  customer?: Customer | null
}

export const TICKET_STATUS_LABELS: Record<number, string> = {
  1: '待派',
  2: '处理中',
  3: '已关闭',
  4: '已作废'
}

export const TICKET_STATUS_COLORS: Record<number, string> = {
  1: 'orange',
  2: 'blue',
  3: 'green',
  4: 'info'
}

export const TICKET_PRIORITY_LABELS: Record<number, string> = {
  1: '低',
  2: '中',
  3: '高'
}

export const TICKET_PRIORITY_COLORS: Record<number, string> = {
  1: 'default',
  2: 'gold',
  3: 'red'
}

export const TICKET_ACTION_LABELS: Record<string, string> = {
  create: '建单',
  assign: '派单',
  handle: '处理',
  close: '关闭',
  cancel: '作废',
  comment: '备注'
}

export function pageTicket(params: {
  keyword?: string
  status?: number
  assignee?: number
  overdue?: boolean
  /** 可见范围：all 全部 / mine 我的 / group 我们组待认领 */
  scope?: string
  operatorId?: number
  pageNum?: number
  pageSize?: number
}) {
  return request.get<Pg<Ticket>>('/ticket/page', params)
}

export function createTicket(data: Partial<Ticket>) {
  // 操作人由后端从登录态解析，前端不再传 operator（避免伪造 creator）
  return request.post<Ticket>('/ticket/create', data)
}

export function assignTicket(id: Id, assignee: number) {
  return request.post<boolean>('/ticket/assign', null, { params: { id, assignee } })
}

/** 派给处理组：单子挂在组下，组内谁都能用“处理”认领 */
export function assignGroupTicket(id: Id, groupId: number) {
  return request.post<boolean>('/ticket/assign-group', null, { params: { id, groupId } })
}

export function handleTicket(id: Id, remark: string) {
  return request.post<boolean>('/ticket/handle', null, { params: { id, remark } })
}

export function closeTicket(id: Id, remark: string) {
  return request.post<boolean>('/ticket/close', null, { params: { id, remark } })
}

/** 作废：误建/重复的单子不再处理，原因写进流转记录；已关闭的不能作废 */
export function cancelTicket(id: Id, remark?: string) {
  return request.post<boolean>('/ticket/cancel', null, { params: { id, remark } })
}

export function getTicketDetail(id: Id) {
  return request.get<TicketDetail>('/ticket/detail', { id })
}

/** 从坐席在途通话建单：号码与 LinkedID 由后端补齐，前端不传脱敏号码 */
export function createTicketFromSeat(seatId: Id, title: string) {
  return request.post<Ticket>('/ticket/create-from-seat', null, { params: { seatId, title } })
}
