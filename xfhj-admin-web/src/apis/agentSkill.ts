import request from '@/utils/request'
import type { Id, Pg } from './types'

export type SkillType = 'INTERCEPTOR' | 'FUNCTION'
export type SkillHookPoint = 'onSessionStart' | 'interceptUserText' | 'beforeTurn' | 'afterTurn' | 'onSessionEnd'
export type SkillRuleType = 'MODEL' | 'KEYWORD' | 'ROUND' | 'DURATION' | 'TIME' | 'VARIABLE'
export type SkillActionType = 'HTTP' | 'HANGUP' | 'TRANSFER' | 'SAY' | 'INSTRUCTION_SAY' | 'SMS' | 'VARIABLE'

export const SKILL_TYPE_OPTIONS = [
  { label: '链路型（钩子拦截）', value: 'INTERCEPTOR' },
  { label: '工具型（模型调用）', value: 'FUNCTION' }
]

export const SKILL_TYPE_LABELS: Record<string, string> = {
  INTERCEPTOR: '链路型',
  FUNCTION: '工具型'
}

export const HOOK_POINT_OPTIONS = [
  { label: '电话接通', value: 'onSessionStart' },
  { label: '用户说完', value: 'interceptUserText' },
  { label: '模型回复前', value: 'beforeTurn' },
  { label: '模型回复后', value: 'afterTurn' },
  { label: '电话结束', value: 'onSessionEnd' }
]

export const HOOK_POINT_LABELS: Record<string, string> = {
  onSessionStart: '电话接通',
  interceptUserText: '用户说完',
  beforeTurn: '模型回复前',
  afterTurn: '模型回复后',
  onSessionEnd: '电话结束'
}

export const RULE_TYPE_OPTIONS = [
  { label: '关键词', value: 'KEYWORD' },
  { label: '模型理解', value: 'MODEL' },
  { label: '交互轮次', value: 'ROUND' },
  { label: '通话时长', value: 'DURATION' },
  { label: '当前时间', value: 'TIME' },
  { label: '变量判断', value: 'VARIABLE' }
]

export const RULE_TYPE_LABELS: Record<string, string> = {
  KEYWORD: '关键词',
  MODEL: '模型理解',
  ROUND: '交互轮次',
  DURATION: '通话时长',
  TIME: '当前时间',
  VARIABLE: '变量判断'
}

/** 匹配方式：0 正则、1 包含、2 精准 */
export const MATCH_TYPE_OPTIONS = [
  { label: '包含', value: 1 },
  { label: '精准', value: 2 },
  { label: '正则', value: 0 }
]

export const MATCH_TYPE_LABELS: Record<number, string> = {
  0: '正则',
  1: '包含',
  2: '精准'
}

export const ACTION_TYPE_OPTIONS = [
  { label: '三方接口调用', value: 'HTTP' },
  { label: '播放固定话术', value: 'SAY' },
  { label: '指令驱动播报', value: 'INSTRUCTION_SAY' },
  { label: '转人工', value: 'TRANSFER' },
  { label: '挂机', value: 'HANGUP' },
  { label: '发送短信', value: 'SMS' },
  { label: '写入变量', value: 'VARIABLE' }
]

export const ACTION_TYPE_LABELS: Record<string, string> = {
  HTTP: '三方接口',
  SAY: '话术播报',
  INSTRUCTION_SAY: '指令播报',
  TRANSFER: '转人工',
  HANGUP: '挂机',
  SMS: '发短信',
  VARIABLE: '写变量'
}

/**
 * 各挂载点允许的动作，与后端 SkillActionExecutor 白名单一致。
 * 电话接通/模型回复前没有播报链路，不能播话术；电话结束已无通话可挂断/转接。
 */
export const HOOK_ALLOWED_ACTIONS: Record<string, SkillActionType[]> = {
  onSessionStart: ['HTTP', 'HANGUP', 'TRANSFER', 'SMS', 'VARIABLE'],
  interceptUserText: ['HTTP', 'HANGUP', 'TRANSFER', 'SAY', 'INSTRUCTION_SAY', 'SMS', 'VARIABLE'],
  beforeTurn: ['HTTP', 'HANGUP', 'TRANSFER', 'SMS', 'VARIABLE'],
  afterTurn: ['HTTP', 'HANGUP', 'TRANSFER', 'SAY', 'INSTRUCTION_SAY', 'SMS', 'VARIABLE'],
  onSessionEnd: ['HTTP', 'SMS', 'VARIABLE']
}

export const BODY_TYPE_OPTIONS = [
  { label: 'FORM 表单', value: 'FORM' },
  { label: 'JSON 报文', value: 'JSON' },
  { label: 'RAW 原始', value: 'RAW' }
]

export const VARIABLE_OPERATOR_OPTIONS = [
  { label: '等于', value: '=' },
  { label: '不等于', value: '!=' },
  { label: '大于', value: '>' },
  { label: '大于等于', value: '>=' },
  { label: '小于', value: '<' },
  { label: '小于等于', value: '<=' },
  { label: '存在', value: 'exist' },
  { label: '不存在', value: 'not exist' }
]

export interface SkillRule {
  type: SkillRuleType
  prompt?: string
  role?: string[]
  matchType?: number
  keyword?: string[]
  regex?: string
  min?: number
  max?: number | null
  turns?: Array<{ min: number; max?: number | null }>
  timeSlots?: Array<{ start: string; end: string }>
  logic?: 'AND' | 'OR'
  conditions?: Array<{ variableName: string; operator: string; variableValue: string }>
}

export interface RuleConfig {
  logic: 'AND' | 'OR'
  rules: SkillRule[]
}

export interface SkillParameterProperty {
  type?: string
  description?: string
  enum?: unknown[]
}

export interface SkillParameters {
  type?: 'object'
  properties?: Record<string, SkillParameterProperty>
  required?: string[]
}

export interface HttpToolConfig {
  url?: string
  method?: 'GET' | 'POST'
  bodyType?: 'FORM' | 'JSON' | 'RAW'
  headers?: Record<string, string>
  contextParams?: Record<string, string>
  timeoutMs?: number
  replaceAi?: boolean
  content?: string
  variables?: Record<string, unknown>
}

export interface ActionConfig {
  type: SkillActionType
  parameters?: SkillParameters
  http?: HttpToolConfig | null
  hangup?: { message?: string } | null
  transfer?: { seatName?: string; ringTime?: number } | null
  say?: { content?: string } | null
  instruction?: { content?: string } | null
  sms?: { smsCode?: string; phone?: string; templateParams?: Record<string, string> } | null
  variable?: { variables?: Array<{ name: string; value: string }> } | null
}

export interface SkillRow {
  id: Id
  agentId: Id
  skillName: string
  skillCode?: string
  description?: string
  skillType: SkillType
  hookPoint?: SkillHookPoint
  actionType?: SkillActionType
  orderNo?: number
  enabled: boolean
  createTime?: string
  createUserName?: string
}

export interface SkillDetail extends SkillRow {
  conditionJson?: RuleConfig | null
  actionJson?: ActionConfig | null
}

export interface SkillPayload {
  id?: Id
  agentId: Id | undefined
  skillName: string
  skillCode?: string
  description: string
  skillType: SkillType
  hookPoint?: SkillHookPoint | null
  conditionJson?: RuleConfig | null
  actionJson: ActionConfig
  orderNo: number
  enabled: boolean
}

export interface SkillQuery {
  agentId?: Id
  skillName?: string
  skillType?: SkillType
  hookPoint?: SkillHookPoint
  enabled?: boolean
  pageNum?: number
  pageSize?: number
}

/** 智能体技能分页：GET /agent-skill/page（注意与技能组 /skill/* 区分） */
export function pageAgentSkills(params: SkillQuery) {
  return request.get<Pg<SkillRow>>('/agent-skill/page', params as Record<string, unknown>)
}

export function getAgentSkill(id: Id) {
  return request.get<SkillDetail>(`/agent-skill/${id}`)
}

export function createAgentSkill(data: SkillPayload) {
  return request.post<boolean>('/agent-skill', data)
}

export function updateAgentSkill(data: SkillPayload) {
  return request.put<boolean>('/agent-skill', data)
}

export function removeAgentSkill(id: Id) {
  return request.delete<boolean>(`/agent-skill/${id}`)
}

export function changeAgentSkillEnabled(id: Id, enabled: boolean) {
  return request.post<boolean>(`/agent-skill/${id}/enabled`, undefined, { params: { enabled } })
}

export interface SkillSimulatePayload {
  userText?: string
  botText?: string
  turnSeq?: number
  durationMinutes?: number
  variables?: Record<string, unknown>
}

export interface SkillSimulateResult {
  id: Id
  skillName: string
  skillType: SkillType
  hookPoint?: SkillHookPoint
  actionType?: SkillActionType
  enabled: boolean
  matched: boolean
  ruleSummary: string[]
  note?: string
}

/** 技能试跑：只评估触发条件，不执行动作 */
export function simulateAgentSkill(id: Id, data: SkillSimulatePayload) {
  return request.post<SkillSimulateResult>(`/agent-skill/${id}/simulate`, data)
}
