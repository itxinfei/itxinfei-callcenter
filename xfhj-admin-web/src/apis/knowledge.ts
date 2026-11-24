import request from '@/utils/request'
import type { Id, Pg } from './types'

/** 触发通道：interceptor=拦截器门控（关键词命中即检索）/ function=模型工具调用（由模型自行决定） */
export type KbTriggerType = 'interceptor' | 'function'

/** 检索方式：embedding 向量 / keywords 全文关键词 / hybrid 混合（MaxKB 侧映射 blend） */
export type KbSearchMode = 'embedding' | 'keywords' | 'hybrid'

/** 来源：0 系统内置、1 MaxKB、99 自定义 HTTP */
export type KbSource = 0 | 1 | 99

export const KB_SOURCE_OPTIONS = [
  { label: '系统知识库', value: 0 },
  { label: 'MaxKB 知识库', value: 1 },
  { label: '自定义 HTTP', value: 99 }
]

export const KB_TRIGGER_TYPE_OPTIONS = [
  { label: '拦截器门控', value: 'interceptor' },
  { label: '模型工具调用', value: 'function' }
]

export const KB_SEARCH_MODE_OPTIONS = [
  { label: '向量检索', value: 'embedding' },
  { label: '关键词检索', value: 'keywords' },
  { label: '混合检索', value: 'hybrid' }
]

export const KB_SOURCE_LABELS: Record<number, string> = {
  0: '系统知识库',
  1: 'MaxKB',
  99: '自定义 HTTP'
}

export const KB_TRIGGER_TYPE_LABELS: Record<string, string> = {
  interceptor: '拦截器门控',
  function: '模型工具调用'
}

export const KB_SEARCH_MODE_LABELS: Record<string, string> = {
  embedding: '向量',
  keywords: '关键词',
  hybrid: '混合'
}

/** 门控是对话题的轻量过滤，不走模型；OR/AND 组合关键词与疑问词，KEYWORD_ONLY 只看关键词 */
export const KB_GATE_LOGIC_OPTIONS = [
  { label: 'OR 任一命中', value: 'OR' },
  { label: 'AND 同时命中', value: 'AND' },
  { label: '仅关键词', value: 'KEYWORD_ONLY' }
]

/** 检索配置：不同来源只用各自字段，其余留空 */
export interface KbSearchConfig {
  /** MaxKB 工作空间，留空默认 default */
  workspaceId?: string
  /** MaxKB 知识库 UUID */
  knowledgeId?: string
  /** 自定义 HTTP 接口地址 */
  url?: string
  method?: string
  headers?: Record<string, string>
  queryParamName?: string
  extraBody?: string
  resultPath?: string
  titleField?: string
  contentField?: string
  scoreField?: string
  timeoutMs?: number
  /** 系统内置知识库标识，本期只留口 */
  systemKbId?: string
}

/** 门控规则：keywords/questionMarkers 至少一项，否则运行期永远不命中 */
export interface KbTriggerConfig {
  logic?: string
  keywords?: string[]
  questionMarkers?: string[]
  stopwords?: string[]
  excludePatterns?: string[]
  minLength?: number
  turnMin?: number
  turnMax?: number
}

export interface KnowledgeRow {
  id: Id
  agentId: Id
  code?: string
  name: string
  description?: string
  triggerType: KbTriggerType
  source: number
  searchMode: string
  similarity?: number | string
  topNumber?: number | string
  enabled: boolean
  createTime?: string
  createUserName?: string
}

export interface KnowledgeDetail extends KnowledgeRow {
  searchConfig?: KbSearchConfig | null
  triggerConfig?: KbTriggerConfig | null
}

export interface KnowledgePayload {
  id?: Id
  agentId: Id | undefined
  code?: string
  name: string
  description: string
  triggerType: KbTriggerType
  source: number
  searchMode: string
  similarity: number
  topNumber: number
  enabled?: boolean
  searchConfig?: KbSearchConfig | null
  triggerConfig?: KbTriggerConfig | null
}

export interface KnowledgeQuery {
  agentId?: Id
  name?: string
  source?: number
  triggerType?: KbTriggerType
  enabled?: boolean
  pageNum?: number
  pageSize?: number
}

export function pageKnowledges(params: KnowledgeQuery) {
  return request.get<Pg<KnowledgeRow>>('/knowledge/page', params as Record<string, unknown>)
}

export function getKnowledge(id: Id) {
  return request.get<KnowledgeDetail>(`/knowledge/${id}`)
}

export function createKnowledge(data: KnowledgePayload) {
  return request.post<boolean>('/knowledge', data)
}

export function updateKnowledge(data: KnowledgePayload) {
  return request.put<boolean>('/knowledge', data)
}

export function removeKnowledge(id: Id) {
  return request.delete<boolean>(`/knowledge/${id}`)
}

/** 停用后新会话不再装配该知识库；已在通话中的会话不受影响 */
export function changeKnowledgeEnabled(id: Id, enabled: boolean) {
  return request.post<boolean>(`/knowledge/${id}/enabled`, undefined, { params: { enabled } })
}

export interface KbTestChunk {
  title?: string
  content?: string
  score?: number | null
}

export interface KbTestResult {
  source: number
  sourceName: string
  searchMode: string
  threshold?: number | null
  chunks: KbTestChunk[]
  bestScore?: number | null
  hit: boolean
  elapsedMs: number
  error?: string | null
  note?: string | null
}

/** 检索试搜：用当前配置现场调用一次，失败原因在 error 返回 */
export function testKnowledgeRetrieval(id: Id, data: { query: string; topNumber?: number }) {
  return request.post<KbTestResult>(`/knowledge/${id}/retrieve-test`, data)
}
