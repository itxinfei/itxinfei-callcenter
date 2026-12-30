import request from '@/utils/request'
import type { Id, Pg } from './types'

/**
 * 外呼拦截记录：守卫链拦下每一次外呼尝试都落一条，用于合规审计。
 * 与「通话记录」不同，被拦的号码没有产生真实呼叫，只有这里能看到拦截原因。
 * 号码入库时已掩码（139****0002），页面直接展示，不再二次处理。
 */

/** 规则类型，与后端 InterceptRuleEnum 的 value 一致 */
export const INTERCEPT_RULE_LABELS: Record<string, string> = {
  DNC: '禁呼名单',
  QUIET_PERIOD: '禁呼时段',
  BUDGET_STOP: '预算耗尽停呼',
  RATE_LIMIT: '建连限流'
}

export const INTERCEPT_RULE_OPTIONS = Object.entries(INTERCEPT_RULE_LABELS).map(([value, label]) => ({ label, value }))

export function interceptRuleLabel(value?: string) {
  return (value && INTERCEPT_RULE_LABELS[value]) || value || '—'
}

/** 规则等级/命中层级，与后端 ruleLevel 取值一致 */
export const INTERCEPT_LEVEL_LABELS: Record<string, string> = {
  GLOBAL: '全局',
  TENANT: '租户',
  OVERRIDE: '单号覆盖'
}

export const INTERCEPT_LEVEL_OPTIONS = Object.entries(INTERCEPT_LEVEL_LABELS).map(([value, label]) => ({ label, value }))

export function interceptLevelLabel(value?: string) {
  return (value && INTERCEPT_LEVEL_LABELS[value]) || value || '—'
}

/** 场景：manual 坐席手动外呼 / predictive 预测外呼 */
export const INTERCEPT_SCENE_LABELS: Record<string, string> = {
  manual: '坐席手动外呼',
  predictive: '预测外呼'
}

export const INTERCEPT_SCENE_OPTIONS = Object.entries(INTERCEPT_SCENE_LABELS).map(([value, label]) => ({ label, value }))

export function interceptSceneLabel(value?: string) {
  return (value && INTERCEPT_SCENE_LABELS[value]) || value || '—'
}

export interface InterceptLogRecord {
  id: Id
  /** 被拦号码，掩码后 */
  phone?: string
  /** 场景 manual / predictive */
  scene?: string
  /** 规则类型 DNC / QUIET_PERIOD / BUDGET_STOP / RATE_LIMIT */
  ruleType?: string
  /** 命中层级 GLOBAL / TENANT / OVERRIDE */
  ruleLevel?: string
  /** true 放行 false 拦截 */
  allowed?: boolean
  /** 判定说明 */
  reason?: string
  /** 操作人 ID：手动=坐席 ID，预测=任务创建人 */
  operator?: Id
  /** 预测外呼任务 ID */
  taskId?: Id
  createTime?: string
}

export interface InterceptLogQuery {
  /** 号码，模糊匹配 */
  phone?: string
  scene?: string
  ruleType?: string
  ruleLevel?: string
  taskId?: Id
  /** yyyy-MM-dd HH:mm:ss */
  beginTime?: string
  /** yyyy-MM-dd HH:mm:ss */
  endTime?: string
  pageNum?: number
  pageSize?: number
}

export function pageInterceptLogs(params: InterceptLogQuery) {
  return request.get<Pg<InterceptLogRecord>>('/intercept/page', params as Record<string, unknown>)
}
