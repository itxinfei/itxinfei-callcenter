import request from '@/utils/request'
import type { Pg } from './types'

/** AI 通话摘要列表行，字段口径与后端 SummaryListVO 一致 */
export interface SummaryRow {
  id: string
  callId: string
  phone?: string
  linkedId?: string
  callTime?: string
  /** A高/B中/C低/N未识别 */
  intentLevel?: string
  intentLabel?: string
  summary?: string
  modelName?: string
  createTime?: string
}

/** 摘要详情：比列表多一个判定依据 */
export interface SummaryDetail extends SummaryRow {
  reason?: string
}

export const INTENT_LEVEL_LABELS: Record<string, string> = {
  A: '高意向',
  B: '中意向',
  C: '低意向',
  N: '未识别'
}

export const INTENT_LEVEL_COLORS: Record<string, string> = {
  A: 'green',
  B: 'blue',
  C: 'orange',
  N: 'default'
}

export function pageSummary(params: {
  phone?: string
  intentLevel?: string
  pageNum?: number
  pageSize?: number
}) {
  return request.get<Pg<SummaryRow>>('/summary/page', params as Record<string, unknown>)
}

export function getSummaryDetail(callId: string) {
  return request.get<SummaryDetail>(`/summary/${callId}`)
}

export function regenerateSummary(callId: string) {
  return request.post<void>(`/summary/regenerate/${callId}`)
}
