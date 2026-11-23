import request from '@/utils/request'
import type { Pg } from './types'

/** 坐席状态：0 离线、1 空闲、2 通话中、3 小休、4 话后处理 */
export const SEAT_STATUS_OPTIONS = [
  { label: '离线', value: 0 },
  { label: '空闲', value: 1 },
  { label: '通话中', value: 2 },
  { label: '小休', value: 3 },
  { label: '话后处理', value: 4 }
]

/** 坐席类型：1 人工、2 手机坐席、3 网页坐席 */
export const SEAT_TYPE_OPTIONS = [
  { label: '人工坐席', value: 1 },
  { label: '手机坐席', value: 2 },
  { label: '网页坐席', value: 3 }
]

export interface Seat {
  id?: number
  seatNo: string
  name: string
  extension?: string
  endpointId?: string
  seatType?: number
  status?: number
  enabled?: boolean
  maxConcurrent?: number
  orgId?: number
}

export interface SeatQuery {
  seatNo?: string
  name?: string
  status?: number
  seatType?: number
  enabled?: boolean
  /** 只看在线坐席：状态非离线，用于工作台概览 */
  onlineOnly?: boolean
  pageNum?: number
  pageSize?: number
}

/** 分机注册凭据：绑定或重置密码时返回，密码只在这两处出现 */
export interface ExtensionCredential {
  extension: string
  endpointId?: string
  username: string
  password: string
  transport?: string
  context?: string
  reused?: boolean
}

/** 坐席分页：GET /seat/page */
export function pageSeats(params: SeatQuery) {
  return request.get<Pg<Seat>>('/seat/page', params as Record<string, unknown>)
}

/** 坐席详情：GET /seat/{id} */
export function getSeat(id: number) {
  return request.get<Seat>(`/seat/${id}`)
}

/** 新增坐席：POST /seat */
export function createSeat(data: Seat) {
  return request.post<boolean>('/seat', data)
}

/** 编辑坐席：PUT /seat */
export function updateSeat(data: Seat) {
  return request.put<boolean>('/seat', data)
}

/** 删除坐席：DELETE /seat/{id} */
export function removeSeat(id: number) {
  return request.delete<boolean>(`/seat/${id}`)
}

/** 切换状态：POST /seat/{id}/status?status= */
export function changeSeatStatus(id: number, status: number) {
  return request.post<boolean>(`/seat/${id}/status`, undefined, { params: { status } })
}

/** 绑定分机：POST /seat/{id}/bind-extension?extension= ，同时下发 Asterisk 端点 */
export function bindSeatExtension(id: number, extension: string) {
  // 分机号走 params 编码，避免 +、& 之类的字符破坏查询串
  return request.post<ExtensionCredential>(`/seat/${id}/bind-extension`, undefined, { params: { extension } })
}

/** 查询分机凭据：GET /seat/{id}/extension */
export function getSeatExtension(id: number) {
  return request.get<ExtensionCredential>(`/seat/${id}/extension`)
}

/** 重置分机密码：POST /seat/{id}/reset-password */
export function resetSeatExtensionPassword(id: number) {
  return request.post<ExtensionCredential>(`/seat/${id}/reset-password`)
}
