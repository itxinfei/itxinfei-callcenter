import request from '@/utils/request'
import type { Id, Pg } from './types'

/**
 * 禁呼名单（DNC）：外呼前按被叫号码校验是否命中，命中即拦截。
 * 后端口径：号码统一规范化为纯数字（剥分隔符、剥 86 前缀）后比对；
 * 来源 1 手动录入 / 2 通话标记拉黑 / 3 名单导入。
 */

/** 来源：与后端 DncSourceEnum 一致 */
export const DNC_SOURCE_LABELS: Record<number, string> = {
  1: '手动录入',
  2: '通话标记拉黑',
  3: '名单导入'
}

export const DNC_SOURCE_OPTIONS = [
  { label: '手动录入', value: 1 },
  { label: '通话标记拉黑', value: 2 },
  { label: '名单导入', value: 3 }
]

export function dncSourceLabel(value?: number) {
  return DNC_SOURCE_LABELS[Number(value)] ?? '—'
}

/** 号码规范化：只留数字，13 位且以 86 开头时剥掉前缀——与后端 CallDncServiceImpl#normalize 同口径 */
export function normalizeDncPhone(phone: string) {
  const digits = phone.trim().replace(/\D/g, '')
  return digits.length === 13 && digits.startsWith('86') ? digits.slice(2) : digits
}

export interface DncRecord {
  id: Id
  /** 被禁呼号码，纯数字 */
  phone: string
  source: number
  remark?: string
  enabled: boolean
  createTime?: string
}

export interface DncQuery {
  /** 号码，模糊匹配 */
  phone?: string
  source?: number
  enabled?: boolean
  pageNum?: number
  pageSize?: number
}

export function pageDnc(params: DncQuery) {
  return request.get<Pg<DncRecord>>('/dnc/page', params as Record<string, unknown>)
}

export function getDnc(id: Id) {
  return request.get<DncRecord>(`/dnc/${id}`)
}

export interface DncPayload {
  phone: string
  source?: number
  remark?: string
  enabled?: boolean
}

export function createDnc(data: DncPayload) {
  return request.post<boolean>('/dnc', data)
}

export function updateDnc(data: DncPayload & { id: Id }) {
  return request.put<boolean>('/dnc', data)
}

export function removeDnc(id: Id) {
  return request.delete<boolean>(`/dnc/${id}`)
}

/** 启用/停用；停用后外呼不再拦截该号码 */
export function setDncEnabled(id: Id, enabled: boolean) {
  return request.post<boolean>(`/dnc/${id}/enabled`, null, { params: { enabled } })
}

/** 外呼前命中校验：号码规范化后比对名单，返回 true 表示应拦截 */
export function checkDnc(phone: string) {
  return request.get<boolean>('/dnc/check', { phone })
}

export interface DncImportPayload {
  /** 号码文本：换行/逗号/分号分隔，支持 +86 前缀与空格横线括号 */
  phones: string
  remark?: string
}

export interface DncImportResult {
  imported: number
  duplicateSkipped: number
}

/** 批量导入禁呼名单：规范化后与批内/库内去重，已存在（含停用）跳过 */
export function importDnc(data: DncImportPayload) {
  return request.post<DncImportResult>('/dnc/import', data)
}

/**
 * 人工覆盖：优先级高于全局/租户名单的临时裁决。
 * mode=allow 放行、block 拉黑；effect=single 命中即消费、day 当日有效、permanent 长期。
 * 失效时间由后端按效力推导，页面不传。
 */

export const DNC_OVERRIDE_MODE_LABELS: Record<string, string> = {
  allow: '放行',
  block: '拉黑'
}

export const DNC_OVERRIDE_MODE_OPTIONS = [
  { label: '放行（优先于名单）', value: 'allow' },
  { label: '拉黑（优先于名单）', value: 'block' }
]

export const DNC_OVERRIDE_EFFECT_LABELS: Record<string, string> = {
  single: '单次（命中即失效）',
  day: '当日有效',
  permanent: '长期有效'
}

export const DNC_OVERRIDE_EFFECT_OPTIONS = [
  { label: '单次（命中即失效）', value: 'single' },
  { label: '当日有效', value: 'day' },
  { label: '长期有效', value: 'permanent' }
]

export function dncOverrideModeLabel(value?: string) {
  return (value && DNC_OVERRIDE_MODE_LABELS[value]) || '—'
}

export function dncOverrideEffectLabel(value?: string) {
  return (value && DNC_OVERRIDE_EFFECT_LABELS[value]) || '—'
}

export interface DncOverrideRecord {
  id: Id
  phone: string
  mode: string
  effect: string
  expireTime?: string
  createTime?: string
}

export interface DncOverrideQuery {
  /** 号码，模糊匹配 */
  phone?: string
  mode?: string
  effect?: string
  pageNum?: number
  pageSize?: number
}

export interface DncOverridePayload {
  phone: string
  mode: string
  effect: string
}

export function pageDncOverrides(params: DncOverrideQuery) {
  return request.get<Pg<DncOverrideRecord>>('/dnc-override/page', params as Record<string, unknown>)
}

export function getDncOverride(id: Id) {
  return request.get<DncOverrideRecord>(`/dnc-override/${id}`)
}

export function createDncOverride(data: DncOverridePayload) {
  return request.post<boolean>('/dnc-override', data)
}

export function updateDncOverride(data: DncOverridePayload & { id: Id }) {
  return request.put<boolean>('/dnc-override', data)
}

/** 删除为逻辑删除，记录痕迹保留；拦截证据在「拦截记录」页 */
export function removeDncOverride(id: Id) {
  return request.delete<boolean>(`/dnc-override/${id}`)
}
