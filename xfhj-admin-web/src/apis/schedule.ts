import request from '@/utils/request'
import type { Pg } from './types'

/** 日程类型：0 指定时间、1 相对时间 */
export const SCHEDULE_TYPE_OPTIONS = [
  { label: '指定时间', value: 0 },
  { label: '相对时间', value: 1 }
]

export const WEEK_OPTIONS = [
  { label: '周一', value: 1 },
  { label: '周二', value: 2 },
  { label: '周三', value: 3 },
  { label: '周四', value: 4 },
  { label: '周五', value: 5 },
  { label: '周六', value: 6 },
  { label: '周日', value: 7 }
]

export interface CallSchedule {
  id?: number
  name: string
  level?: number
  type?: number
  startDay?: string
  endDay?: string
  startTime?: string
  endTime?: string
  workCycle?: string
  enabled?: boolean
}

export interface ScheduleQuery {
  name?: string
  type?: number
  enabled?: boolean
  pageNum?: number
  pageSize?: number
}

export function pageSchedules(params: ScheduleQuery) {
  return request.get<Pg<CallSchedule>>('/schedule/page', params as Record<string, unknown>)
}

export function listSchedules() {
  return request.get<CallSchedule[]>('/schedule/list')
}

export function createSchedule(data: CallSchedule) {
  return request.post<boolean>('/schedule', data)
}

export function updateSchedule(data: CallSchedule) {
  return request.put<boolean>('/schedule', data)
}

export function removeSchedule(id: number) {
  return request.delete<boolean>(`/schedule/${id}`)
}

export function changeScheduleEnabled(id: number, enabled: boolean) {
  return request.post<boolean>(`/schedule/${id}/enabled`, undefined, { params: { enabled } })
}
