import request from '@/utils/request'
import type { Id, Pg } from './types'

/** 固定 5 项评分，各 0-20 分，合计 100；后端同样按这 5 项求和 */
export interface QualityDimension {
  key: 'scoreService' | 'scoreBusiness' | 'scoreStandard' | 'scoreEmotion' | 'scoreRecord'
  label: string
  hint: string
}

export const QUALITY_DIMENSIONS: QualityDimension[] = [
  { key: 'scoreService', label: '服务态度', hint: '语气、礼貌用语、首问响应' },
  { key: 'scoreBusiness', label: '业务准确', hint: '答案正确、流程完整、无错漏' },
  { key: 'scoreStandard', label: '沟通规范', hint: '开场/结束语、禁语、转接说明' },
  { key: 'scoreEmotion', label: '情绪控制', hint: '不急不躁、冲突化解' },
  { key: 'scoreRecord', label: '信息记录', hint: '工单/备注是否完整可追溯' }
]

export const QUALITY_LEVEL_OPTIONS = [
  { label: '优秀', value: 1 },
  { label: '合格', value: 2 },
  { label: '待改进', value: 3 }
]

export const QUALITY_LEVEL_LABELS: Record<number, string> = {
  1: '优秀',
  2: '合格',
  3: '待改进'
}

/** 等级色：优秀绿、合格蓝、待改进橙 */
export const QUALITY_LEVEL_COLORS: Record<number, string> = {
  1: 'green',
  2: 'blue',
  3: 'orange'
}

export interface QualityInspect {
  id?: Id
  callId: Id
  phone?: string
  extension?: string
  callTime?: string
  fileId?: string
  scoreService?: number | string
  scoreBusiness?: number | string
  scoreStandard?: number | string
  scoreEmotion?: number | string
  scoreRecord?: number | string
  totalScore?: number | string
  level?: number | string
  /** 质检来源：1 人工，2 自动 */
  source?: number | string
  inspector?: string
  comment?: string
  createTime?: string
}

/** 质检来源口径：历史数据都是人工，AI 打分写 2 */
export const QUALITY_SOURCE_LABELS: Record<number, string> = {
  1: '人工',
  2: 'AI'
}

export const QUALITY_SOURCE_COLORS: Record<number, string> = {
  1: 'default',
  2: 'purple'
}

export interface QualityInspectQuery {
  callId?: Id
  extension?: string
  level?: number
  inspector?: string
  pageNum?: number
  pageSize?: number
}

export function pageQuality(params: QualityInspectQuery) {
  return request.get<Pg<QualityInspect>>('/quality/page', params as Record<string, unknown>)
}

export function getQuality(id: Id) {
  return request.get<QualityInspect>(`/quality/${id}`)
}

export function createQuality(data: QualityInspect) {
  return request.post<boolean>('/quality', data)
}

export function updateQuality(data: QualityInspect) {
  return request.put<boolean>('/quality', data)
}

export function removeQuality(id: Id) {
  return request.delete<boolean>(`/quality/${id}`)
}

export interface QualityInspectorRow {
  inspector: string
  total: number
  avgScore: number
  excellent: number
}

export interface QualitySummary {
  total: number
  excellent: number
  qualified: number
  improve: number
  avgScore: number
  avgService: number
  avgBusiness: number
  avgStandard: number
  avgEmotion: number
  avgRecord: number
  inspectors: QualityInspectorRow[]
}

/** 质检汇总；beginTime/endTime 可传 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss，不传为全部 */
export function getQualitySummary(params?: { beginTime?: string; endTime?: string }) {
  return request.get<QualitySummary>('/quality/summary', params as Record<string, unknown>)
}

/** 总分与等级按后端口径前端先算一份，提交时仍以后端返回为准 */
export function scoreLevel(total: number): number {
  return total >= 90 ? 1 : total >= 70 ? 2 : 3
}

/** 文本来源：TEXT 直接用通话对话文本（AI 通话自带），ASR 需录音转写（人工坐席） */
export const QUALITY_TEXT_SOURCE_OPTIONS = [
  { label: '对话文本（AI 通话自带）', value: 'TEXT' },
  { label: '录音转写（人工坐席，需 ASR）', value: 'ASR' }
]

export interface QualitySetting {
  id?: Id
  /** 1 开启挂断后自动质检，0 关闭 */
  enabled?: number
  /** 质检用模型（call_model.id） */
  modelId?: Id | null
  source?: string
  inspector?: string
  prompt?: string
  minSeconds?: number
}

/** 读当前租户的质检设置，未配置时后端返回内置默认值 */
export function getQualitySetting() {
  return request.get<QualitySetting>('/quality/setting')
}

export function saveQualitySetting(data: QualitySetting) {
  return request.put<boolean>('/quality/setting', data)
}

/** 对指定通话按当前设置里的模型自动打分；已有质检记录时后端提示，不覆盖人工结果 */
export function autoInspectQuality(callId: Id) {
  return request.post<QualityInspect>(`/quality/auto/${callId}`)
}
