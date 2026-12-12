import request from '@/utils/request'
import type { Pg } from './types'

/** 智能体列表行，模型名与音色名由后端关联查询带出 */
export interface AgentRow {
  id: string
  name: string
  provider: string
  description?: string
  model?: string
  voice?: string
  status: boolean
  createTime?: string
  createUser?: string
  createUserName?: string
}

/** 智能体完整配置，字段与底座 call_agent 一致 */
export interface AgentDetail extends AgentRow {
  modelId: string
  voice?: string
  greeting?: string
  instructions?: string
  turnDetectionThreshold?: number
  silenceDurationMs?: number
  idleTimeoutMs?: number | null
  idleHangupCount?: number | null
  idleHangupText?: string
  modelParams?: Record<string, unknown> | null
  skills?: AgentSkill[]
  knowledges?: AgentKnowledge[]
}

export interface AgentSkill {
  id: string
  agentId: string
  skillName: string
  skillCode?: string
  description?: string
  skillType?: number
  hookPoint?: number
  orderNo?: number
  enabled?: boolean
}

export interface AgentKnowledge {
  id: string
  agentId: string
  code: string
  name: string
  description?: string
  triggerType?: number
  source?: number
  searchMode?: number
  enabled?: boolean
}

export interface AgentModelOption {
  id: string
  name: string
  provider: string
  type?: number
  model: string
}

export interface AgentVoiceOption {
  id: string
  name: string
  voiceId?: string
  modelId: string
  createType?: number
}

export interface AgentQuery {
  name?: string
  provider?: string
  status?: boolean
  pageNum?: number
  pageSize?: number
}

export interface AgentPayload {
  id?: string
  name: string
  provider: string
  modelId: string
  description?: string
  voice?: string
  greeting?: string
  instructions?: string
  turnDetectionThreshold?: number
  silenceDurationMs?: number
  idleTimeoutMs?: number | null
  idleHangupCount?: number | null
  idleHangupText?: string
  modelParams?: Record<string, unknown> | null
  status: boolean
}

export function pageAgents(params: AgentQuery) {
  return request.get<Pg<AgentRow>>('/agent/page', params as Record<string, unknown>)
}

export function getAgent(id: string) {
  return request.get<AgentDetail>(`/agent/${id}`)
}

export function listAgentModels() {
  return request.get<AgentModelOption[]>('/agent/model/list')
}

export function listAgentVoices(modelId?: string) {
  return request.get<AgentVoiceOption[]>('/agent/voice/list', modelId ? { modelId } : undefined)
}

export function createAgent(data: AgentPayload) {
  return request.post<boolean>('/agent', data)
}

export function updateAgent(data: AgentPayload) {
  return request.put<boolean>('/agent', data)
}

export function removeAgent(id: string) {
  return request.delete<boolean>(`/agent/${id}`)
}

export function changeAgentStatus(id: string, status: boolean) {
  return request.post<boolean>(`/agent/${id}/status`, undefined, { params: { status } })
}
