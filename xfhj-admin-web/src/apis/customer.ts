import request from '@/utils/request'
import type { CallControlCall } from './callControl'
import type { Id, Pg } from './types'

export interface Customer {
  id: Id
  /** 脱敏号码，全号只在服务端 */
  maskedPhone: string
  name?: string
  company?: string
  tags?: string
  level?: number
  remark?: string
  updateTime?: string
  /** 来源：1 手动建档 2 接通自动建档 */
  source?: number
  /** 累计通话次数（含未接通） */
  totalCalls?: number
  /** 接通次数 */
  connectedCalls?: number
  /** 最近一次通话时间 */
  lastCallTime?: string
}

export const CUSTOMER_LEVEL_LABELS: Record<number, string> = {
  1: '普通',
  2: '重点',
  3: 'VIP'
}

export const CUSTOMER_LEVEL_COLORS: Record<number, string> = {
  1: 'default',
  2: 'blue',
  3: 'red'
}

export function pageCustomer(params: {
  keyword?: string
  level?: number
  pageNum?: number
  pageSize?: number
}) {
  return request.get<Pg<Customer>>('/customer/page', { params })
}

/** 建档：同一号码重复提交，后端按更新处理 */
export function saveCustomer(data: Partial<Customer> & { phone: string }, operator?: number) {
  return request.post<Customer>('/customer/save', data, { params: { operator } })
}

export function updateCustomer(data: Partial<Customer> & { id: Id }, operator?: number) {
  return request.post<Customer>('/customer/update', data, { params: { operator } })
}

export function removeCustomer(id: Id) {
  return request.post<boolean>('/customer/remove', null, { params: { id } })
}

/** 弹屏里就地建档：只传姓名/公司/标签/等级/备注，号码由后端从在途通话补齐 */
export function saveCustomerFromSeat(
  seatId: Id,
  data: { name?: string; company?: string; tags?: string; level?: number; remark?: string },
  operator?: number
) {
  return request.post<Customer>('/customer/save-from-seat', data, { params: { seatId, operator } })
}

/** 按档案回拨：全号只在服务端取，前端只传客户 id 和坐席，号码不进浏览器 */
export function dialCustomer(id: Id, seatId: Id, device?: string) {
  return request.post<CallControlCall>(`/customer/${id}/dial`, null, { params: { seatId, device } })
}
