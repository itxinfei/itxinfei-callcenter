import request from '@/utils/request'
import type { Id, Pg } from './types'

/** 计费维度：TRUNK 线路、NUMBER 号码 */
export const BILLING_DIMENSION_OPTIONS = [
  { label: '线路', value: 'TRUNK' },
  { label: '号码', value: 'NUMBER' }
]

/** 日终账单状态：OK 正常 / WARN 预警 / STOP 停呼 */
export const BILLING_BUDGET_STATUS = {
  OK: '正常',
  WARN: '预警',
  STOP: '已停呼'
} as const

export interface BillingRate {
  id?: Id
  dimension: string
  targetId: number | string
  connectFeeFen?: number
  perMinuteFeeFen?: number
  minSeconds?: number
  roundSeconds?: number
  enabled?: boolean
}

export interface BillingDaily {
  billDate?: string
  dimension?: string
  targetId?: number | string
  callCount?: number
  totalSeconds?: number
  billableSeconds?: number
  amountFen?: number
  recalculatedAt?: string
}

export interface BillingBudget {
  month: string
  budgetFen?: number
  spentFen?: number
  usedPercent?: number
  warnPercent?: number
  stopEnabled?: boolean
  status?: keyof typeof BILLING_BUDGET_STATUS | string
}

/* -------------------------------- 费率 -------------------------------- */

export function listBillingRates(dimension: string) {
  return request.get<BillingRate[]>('/billing/rate/list', { dimension })
}

export function createBillingRate(data: BillingRate) {
  return request.post<boolean>('/billing/rate', data)
}

export function updateBillingRate(data: BillingRate) {
  return request.put<boolean>('/billing/rate', data)
}

export function removeBillingRate(id: Id) {
  return request.delete<boolean>('/billing/rate', { id })
}

export function changeBillingRateEnabled(id: Id, enabled: boolean) {
  return request.put<boolean>('/billing/rate/enabled', undefined, { params: { id, enabled } })
}

/* -------------------------------- 账单 -------------------------------- */

export function pageBillingDaily(params: { month: string; pageNum?: number; pageSize?: number }) {
  return request.get<Pg<BillingDaily>>('/billing/daily/page', params as Record<string, unknown>)
}

/** 重算某日账单：先删当日已算行再重跑聚合 */
export function rebuildBillingDay(date: string) {
  return request.post<number>('/billing/rebuild', undefined, { params: { date } })
}

/* -------------------------------- 预算 -------------------------------- */

export function getBillingBudgetOverview(month: string) {
  return request.get<BillingBudget>('/billing/budget/overview', { month })
}

export function saveBillingBudget(data: BillingBudget) {
  return request.put<boolean>('/billing/budget', data)
}

export function changeBillingStopEnabled(month: string, enabled: boolean) {
  return request.put<boolean>('/billing/budget/stop-enabled', undefined, { params: { month, enabled } })
}
