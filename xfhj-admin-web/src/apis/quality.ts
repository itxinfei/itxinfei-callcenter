import request from '@/utils/request'
import type { Id, Pg } from './types'

/** 固定 5 项评分，各 0-20 分，合计 100；后端同样按这 5 项求和 */
export interface QualityDimension {
  key: 'scoreService' | 'scoreBusiness' | 'scoreStandard' | 'scoreEmotion' | 'scoreRecord'
  label: string
  hint: string
}

/** 内置默认维度，后台「评分规则」没落库时用这一份，和后端 DEFAULT_RULES 保持一致 */
export const QUALITY_DIMENSIONS: QualityDimension[] = [
  { key: 'scoreService', label: '服务态度', hint: '语气、礼貌用语、首问响应' },
  { key: 'scoreBusiness', label: '业务准确', hint: '答案正确、流程完整、无错漏' },
  { key: 'scoreStandard', label: '沟通规范', hint: '开场/结束语、禁语、转接说明' },
  { key: 'scoreEmotion', label: '情绪控制', hint: '不急不躁、冲突化解' },
  { key: 'scoreRecord', label: '信息记录', hint: '工单/备注是否完整可追溯' }
]

/** 评分规则维度 key 固定：顺序对应后端 score_service / score_business / score_standard / score_emotion / score_record */
export const QUALITY_RULE_KEYS = ['service', 'business', 'standard', 'emotion', 'record'] as const

export interface QualityRuleDimension {
  key: string
  name: string
  hint: string
  /** 该项满分，后端按此项校验超出即报错 */
  max: number
}

export interface QualityRules {
  dimensions: QualityRuleDimension[]
  /** 优秀线（占总分百分比） */
  excellent: number
  /** 合格线（占总分百分比） */
  pass: number
}

/** 与后端 CallQualityServiceImpl#DEFAULT_RULES 同构，改默认值两边要一起改 */
export const DEFAULT_QUALITY_RULES: QualityRules = {
  dimensions: [
    { key: 'service', name: '服务态度', hint: '语气礼貌、耐心、不敷衍', max: 20 },
    { key: 'business', name: '业务准确', hint: '答案正确、流程完整、无错漏', max: 20 },
    { key: 'standard', name: '沟通规范', hint: '开场收尾语规范、无禁语', max: 20 },
    { key: 'emotion', name: '情绪控制', hint: '不急不躁、能化解冲突', max: 20 },
    { key: 'record', name: '信息记录', hint: '关键信息完整、可追溯', max: 20 }
  ],
  excellent: 90,
  pass: 70
}

export function cloneQualityRules(rules: QualityRules): QualityRules {
  return {
    dimensions: rules.dimensions.map((item) => ({ ...item })),
    excellent: rules.excellent,
    pass: rules.pass
  }
}

/** 后端存的是 JSON 字符串；解析失败或结构不对一律回退内置默认，页面不至于白屏 */
export function parseQualityRules(json?: string | null): QualityRules {
  if (!json) return cloneQualityRules(DEFAULT_QUALITY_RULES)
  try {
    const raw = JSON.parse(json) as Partial<QualityRules>
    const dims = Array.isArray(raw.dimensions) ? raw.dimensions : []
    if (dims.length !== QUALITY_RULE_KEYS.length) return cloneQualityRules(DEFAULT_QUALITY_RULES)
    const dimensions = QUALITY_RULE_KEYS.map((key, index) => {
      const dim = dims[index] as Partial<QualityRuleDimension>
      const max = Number(dim?.max)
      return {
        key,
        name: String(dim?.name || '').trim() || QUALITY_DIMENSIONS[index].label,
        hint: String(dim?.hint || '').trim(),
        max: Number.isFinite(max) && max >= 1 && max <= 100 ? max : 20
      }
    })
    const excellent = Number(raw.excellent)
    const pass = Number(raw.pass)
    return {
      dimensions,
      excellent: Number.isFinite(excellent) && excellent >= 0 && excellent <= 100 ? excellent : 90,
      pass: Number.isFinite(pass) && pass >= 0 && pass <= 100 ? pass : 70
    }
  } catch {
    return cloneQualityRules(DEFAULT_QUALITY_RULES)
  }
}

export function stringifyQualityRules(rules: QualityRules): string {
  return JSON.stringify({
    dimensions: rules.dimensions.map((item) => ({
      key: item.key,
      name: item.name.trim(),
      hint: item.hint.trim(),
      max: item.max
    })),
    excellent: rules.excellent,
    pass: rules.pass
  })
}

export function rulesMaxTotal(rules: QualityRules): number {
  return rules.dimensions.reduce((sum, item) => sum + item.max, 0)
}

/** 等级按总分占满分比例对照优秀线/合格线，满分不是 100 也不失真 */
export function scoreLevelByRules(total: number, rules: QualityRules): number {
  const maxTotal = rulesMaxTotal(rules)
  if (maxTotal <= 0) return 3
  const percent = Math.round((total * 100) / maxTotal)
  return percent >= rules.excellent ? 1 : percent >= rules.pass ? 2 : 3
}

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
  /** 评分规则 JSON（五维名称/含义/满分 + 优秀线/合格线），留空用内置默认 */
  rules?: string | null
  minSeconds?: number
  /** 每日自动抽检：1 开启，0 关闭；凌晨按昨日通话自动生成并执行一次 */
  autoSampleEnabled?: number
  /** 自动抽检比例（百分比 1-100） */
  autoSampleRatio?: number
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

// ── 质检抽检：按比例抽通话自动质检，人工复核改分 ──

export interface QualitySample {
  id: Id
  name: string
  /** 抽检比例 1-100（百分比） */
  ratio: number
  beginTime?: string
  endTime?: string
  /** 0待执行 1已执行 */
  status: number
  totalCount: number
  successCount: number
  remark?: string
}

export interface QualitySampleQuery {
  name?: string
  status?: number
  pageNum?: number
  pageSize?: number
}

export function pageQualitySample(params: QualitySampleQuery) {
  return request.get<Pg<QualitySample>>('/quality/sample/page', params as Record<string, unknown>)
}

export interface QualitySampleSave {
  name: string
  ratio: number
  beginTime: string
  endTime: string
  remark?: string
}

/** 只登记不执行，执行走 runQualitySample */
export function createQualitySample(data: QualitySampleSave) {
  return request.post<boolean>('/quality/sample', data)
}

export function runQualitySample(id: Id) {
  return request.post<void>(`/quality/sample/${id}/run`)
}

export function removeQualitySample(id: Id) {
  return request.delete<boolean>(`/quality/sample/${id}`)
}

export interface QualitySampleItem {
  id: Id
  sampleId: Id
  callId: Id
  inspectId?: Id | null
  /** 0待复核 1已复核 */
  status: number
  reviewer?: string
  reviewTime?: string
  reviewComment?: string
  phone?: string
  callTime?: string
  totalScore?: number
  scoreService?: number | string
  scoreBusiness?: number | string
  scoreStandard?: number | string
  scoreEmotion?: number | string
  scoreRecord?: number | string
  /** 1优秀 2合格 3待改进 */
  level?: number
}

export function getQualitySampleItems(sampleId: Id, params: { pageNum?: number; pageSize?: number } = {}) {
  return request.get<Pg<QualitySampleItem>>(`/quality/sample/${sampleId}/items`, params as Record<string, unknown>)
}

export interface QualityReviewPayload {
  scoreService: number
  scoreBusiness: number
  scoreStandard: number
  scoreEmotion: number
  scoreRecord: number
  reviewer: string
  comment: string
}

export function reviewQualitySampleItem(itemId: Id, data: QualityReviewPayload) {
  return request.post<void>(`/quality/sample/item/${itemId}/review`, data)
}

/* ============ 质检申诉 ============ */

export interface QualityAppeal {
  id: Id
  inspectId: Id
  phone?: string
  extension?: string
  /** 申诉前总分 */
  originalScore?: number
  /** 1 待处理 2 已通过 3 已驳回 */
  status?: number
  reason?: string
  reply?: string | null
  /** 复核修正总分，通过且填写时改判原质检 */
  revisedScore?: number | null
  reviewTime?: string
  reviewer?: string
  createTime?: string
}

export const QUALITY_APPEAL_STATUS_LABELS: Record<number, string> = {
  1: '待处理',
  2: '已通过',
  3: '已驳回'
}

export const QUALITY_APPEAL_STATUS_COLORS: Record<number, string> = {
  1: 'orange',
  2: 'green',
  3: 'red'
}

export function pageQualityAppeal(params: {
  status?: number
  beginTime?: string
  endTime?: string
  pageNum?: number
  pageSize?: number
}) {
  return request.get<Pg<QualityAppeal>>('/quality/appeal/page', params as Record<string, unknown>)
}

/** 提交申诉：同一质检记录已有在办申诉时后端会拒绝 */
export function submitQualityAppeal(inspectId: Id, reason: string) {
  return request.post<boolean>('/quality/appeal', null, { params: { inspectId, reason } })
}

/** 复核：通过时可带 revisedScore 改判；驳回必须给 reply */
export function reviewQualityAppeal(
  id: Id,
  data: { pass: boolean; reply?: string; revisedScore?: number; reviewer?: string }
) {
  return request.post<boolean>(`/quality/appeal/review/${id}`, null, {
    params: {
      pass: data.pass,
      reply: data.reply,
      revisedScore: data.revisedScore,
      reviewer: data.reviewer
    }
  })
}
