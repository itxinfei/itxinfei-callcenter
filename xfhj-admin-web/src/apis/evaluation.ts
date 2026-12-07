import request from '@/utils/request'
import type { Pg } from './types'

/** 评价模式：1 五分制 2 两键制 3 关闭 */
export type EvalMode = number

/** 一条服务评价记录：客户按键的原始键位是唯一证据，归一化分值随模式而变 */
export interface EvalRecord {
  id?: number
  callId?: string
  phone?: string
  extension?: string
  /** 本次使用的评价模式：1 五分制 2 两键制 */
  mode?: number
  /** 客户按下的原始键 */
  rawKey?: string
  /** 归一化分值 1-5，未评价为空 */
  score?: number | null
  evaluated?: boolean
  /** 渠道：1 按键 2 短信 3 页面 */
  channelType?: number
  /** 文字备注 */
  comment?: string
  createTime?: string
}

export interface EvalRecordQuery {
  phone?: string
  extension?: string
  /** 分值下限（含），与 scoreMax 配合组成分值段 */
  scoreMin?: number
  scoreMax?: number
  evaluated?: boolean
  beginTime?: string
  endTime?: string
  pageNum: number
  pageSize: number
}

export interface EvalSetting {
  id?: number
  mode: number
  promptFile: string
  keyTimeoutSeconds: number
  repeatTimes: number
  allowComment: boolean
  /** 低分自动建单：1 开 0 关，默认关 */
  autoTicketOnLow?: number
  enabled: boolean
}

export interface EvalSummary {
  total: number
  evaluated: number
  joinRate: number
  satisfyRate: number
  avgScore: number
}

export function getEvalSetting() {
  return request.get<EvalSetting>('/service-eval/setting')
}

export function saveEvalSetting(data: EvalSetting) {
  return request.put<boolean>('/service-eval/setting', data)
}

export function getEvalSummary() {
  return request.get<EvalSummary>('/service-eval/summary')
}

/** 评价明细分页：客户按键评分逐条可查，按创建时间倒序 */
export function pageEvalRecords(params: EvalRecordQuery) {
  return request.get<Pg<EvalRecord>>('/service-eval/record/page', params as unknown as Record<string, unknown>)
}

/** 分值段筛选：undefined 全部；0 未评价由 evaluated=false 表达 */
export const EVAL_SCORE_BAND_OPTIONS = [
  { label: '全部', value: undefined },
  { label: '未评价', value: 0 },
  { label: '低分（1-2 分）', value: 2 },
  { label: '中分（3 分）', value: 3 },
  { label: '高分（4-5 分）', value: 5 }
]
