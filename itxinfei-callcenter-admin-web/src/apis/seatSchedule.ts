import request from '@/utils/request'
import type { Id, Pg } from './types'

/**
 * 坐席班次（模板）与坐席排班两套接口放在同一个页面维护：
 * 班次是排班的选项来源，分成两个页面会频繁来回跳。
 */

export interface CallShift {
  id?: Id
  name: string
  /** 格式 HH:mm 或 HH:mm:ss */
  startTime: string
  /** 小于 startTime 表示次日结束（跨天夜班） */
  endTime: string
  remark?: string
  enabled?: boolean
}

export interface ShiftQuery {
  name?: string
  enabled?: boolean
  pageNum?: number
  pageSize?: number
}

export function pageShifts(params: ShiftQuery) {
  return request.get<Pg<CallShift>>('/seat-shift/page', params as Record<string, unknown>)
}

/** 启用中的班次，供排班表单下拉 */
export function listEnabledShifts() {
  return request.get<CallShift[]>('/seat-shift/list')
}

export function createShift(data: CallShift) {
  return request.post<boolean>('/seat-shift', data)
}

export function updateShift(data: CallShift) {
  return request.put<boolean>('/seat-shift', data)
}

export function removeShift(id: Id) {
  return request.delete<boolean>(`/seat-shift/${id}`)
}

export function changeShiftEnabled(id: Id, enabled: boolean) {
  return request.post<boolean>(`/seat-shift/${id}/enabled`, undefined, { params: { enabled } })
}

/** 排班行：记录本身 + 坐席与班次的展示字段（后端已组装） */
export interface SeatScheduleRow {
  id?: Id
  workDate: string
  seatId: Id
  seatName?: string
  seatNo?: string
  extension?: string
  shiftId: Id
  shiftName?: string
  startTime?: string
  endTime?: string
  remark?: string
}

export interface SeatScheduleQuery {
  workDateStart?: string
  workDateEnd?: string
  seatId?: Id
  shiftId?: Id
  pageNum?: number
  pageSize?: number
}

export function pageSeatSchedules(params: SeatScheduleQuery) {
  return request.get<Pg<SeatScheduleRow>>('/seat-schedule/page', params as Record<string, unknown>)
}

export function createSeatSchedule(data: SeatScheduleRow) {
  return request.post<boolean>('/seat-schedule', data)
}

export function updateSeatSchedule(data: SeatScheduleRow) {
  return request.put<boolean>('/seat-schedule', data)
}

export function removeSeatSchedule(id: Id) {
  return request.delete<boolean>(`/seat-schedule/${id}`)
}

/** 结束时间早于开始时间即跨天（如 22:00-06:00），展示时补「次日」字样 */
export function isCrossDay(startTime?: string, endTime?: string): boolean {
  if (!startTime || !endTime) return false
  return endTime < startTime
}
