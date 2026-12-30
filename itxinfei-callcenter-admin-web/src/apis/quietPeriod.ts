import request from '@/utils/request'
import type { Id } from './types'

/**
 * 禁呼时段：租户级别的外呼合规开关。
 * 命中时段即拦截外呼并写拦截记录；不配置 = 不拦截。
 * 时间口径 HH:mm 或 HH:mm:ss；起点晚于终点视为跨零点（如 21:00~09:00）。
 */

export interface QuietPeriodRecord {
  id: Id
  startTime: string
  endTime: string
  enabled: boolean
  createTime?: string
  updateTime?: string
}

export interface QuietNowResult {
  quiet: boolean
  period?: QuietPeriodRecord | null
}

export interface QuietPeriodPayload {
  startTime: string
  endTime: string
  enabled?: boolean
}

/** 当前租户全部时段（含停用），按起点升序 */
export function listQuietPeriods() {
  return request.get<QuietPeriodRecord[]>('/quiet-period/list')
}

/** 当前是否落在禁呼时段内，返回命中的那条 */
export function getQuietNow() {
  return request.get<QuietNowResult>('/quiet-period/now')
}

export function createQuietPeriod(data: QuietPeriodPayload) {
  return request.post<boolean>('/quiet-period', data)
}

export function updateQuietPeriod(data: QuietPeriodPayload & { id: Id }) {
  return request.put<boolean>('/quiet-period', data)
}

export function removeQuietPeriod(id: Id) {
  return request.delete<boolean>(`/quiet-period/${id}`)
}

export function setQuietPeriodEnabled(id: Id, enabled: boolean) {
  return request.post<boolean>(`/quiet-period/${id}/enabled`, null, { params: { enabled } })
}

/** 是否跨零点：起点晚于终点 */
export function isCrossDay(start?: string, end?: string) {
  if (!start || !end) return false
  return toMinutes(start) > toMinutes(end)
}

/** 时长（分钟），跨零点按加一天算 */
export function quietDurationMinutes(start?: string, end?: string) {
  if (!start || !end) return 0
  const s = toMinutes(start)
  const e = toMinutes(end)
  return s === e ? 0 : e > s ? e - s : 24 * 60 - s + e
}

export function quietDurationLabel(start?: string, end?: string) {
  const minutes = quietDurationMinutes(start, end)
  if (!minutes) return '—'
  const h = Math.floor(minutes / 60)
  const m = minutes % 60
  return h ? `${h} 小时${m ? ` ${m} 分` : ''}` : `${m} 分钟`
}

function toMinutes(value: string) {
  const [h = '0', m = '0'] = value.split(':')
  return Number(h) * 60 + Number(m)
}
