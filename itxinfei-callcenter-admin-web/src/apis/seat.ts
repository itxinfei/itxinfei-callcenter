import request from '@/utils/request'
import type { Id, Pg } from './types'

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
  id?: Id
  seatNo: string
  name: string
  extension?: string
  endpointId?: string
  seatType?: number
  status?: number
  /** 分机设备注册状态：true 话机已注册在 Asterisk，false 未注册。只读，与 status 不是一回事 */
  registered?: boolean
  enabled?: boolean
  maxConcurrent?: number
  /** 绑定的系统用户ID：工单派给组后，靠这个判断认领人是否在组里 */
  userId?: Id
  orgid?: Id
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
export function getSeat(id: Id) {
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
export function removeSeat(id: Id) {
  return request.delete<boolean>(`/seat/${id}`)
}

/**
 * 绑定系统用户：POST /seat/{id}/bind-user?userId=
 * 换绑走独立接口，不经过编辑表单，避免误改分机、并发等字段。
 */
export function bindSeatUser(id: Id, userId: Id) {
  return request.post<boolean>(`/seat/${id}/bind-user`, undefined, { params: { userId } })
}

/**
 * 解除坐席与系统用户的绑定：POST /seat/{id}/unbind-user
 * 编辑接口走实体更新，null 字段会被忽略，所以清空绑定必须单独调这一个。
 */
export function unbindSeatUser(id: Id) {
  return request.post<boolean>(`/seat/${id}/unbind-user`)
}

/** 切换状态：POST /seat/{id}/status?status= */export function changeSeatStatus(id: Id, status: number) {
  return request.post<boolean>(`/seat/${id}/status`, undefined, { params: { status } })
}

/**
 * 强制复位：POST /seat/{id}/force-reset?status=
 * 仅用于坐席卡在「通话中」、实际已无通话的场景；后端仍会按 Asterisk 通道快照对账，有真实通话时拒绝。
 */
export function forceResetSeat(id: Id, status: number) {
  return request.post<boolean>(`/seat/${id}/force-reset`, undefined, { params: { status } })
}

/** 绑定分机：POST /seat/{id}/bind-extension?extension= ，同时下发 Asterisk 端点 */
export function bindSeatExtension(id: Id, extension: string) {
  // 分机号走 params 编码，避免 +、& 之类的字符破坏查询串
  return request.post<ExtensionCredential>(`/seat/${id}/bind-extension`, undefined, { params: { extension } })
}

/** 查询分机凭据：GET /seat/{id}/extension */
export function getSeatExtension(id: Id) {
  return request.get<ExtensionCredential>(`/seat/${id}/extension`)
}

/** 重置分机密码：POST /seat/{id}/reset-password */
export function resetSeatExtensionPassword(id: Id) {
  return request.post<ExtensionCredential>(`/seat/${id}/reset-password`)
}
