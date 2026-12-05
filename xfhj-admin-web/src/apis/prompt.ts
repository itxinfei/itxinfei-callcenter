import request from '@/utils/request'
import type { Id, Pg } from './types'

/**
 * AI 提示词，对应 tb_ai_prompt。
 * <br/>
 * 全局配置（表内无租户字段），所有租户共用；运行期按 contextKey 实时查库，改完立即生效。
 */
export interface AiPrompt {
  id?: Id
  /** 提示词KEY，如 INTENT_SYSTEM_PROMPT；全局唯一 */
  contextKey: string
  /** 提示词全文，支持 {变量} 占位符 */
  content: string
  note?: string | null
  updateUser?: Id
  updateTime?: string
}

/** 列表项：只带内容摘要，全文走详情 */
export interface AiPromptListItem {
  id?: Id
  contextKey: string
  contentSummary: string
  note?: string | null
  updateUser?: Id
  updateTime?: string
}

export interface AiPromptQuery {
  contextKey?: string
  note?: string
  pageNum?: number
  pageSize?: number
}

export function pagePrompts(params: AiPromptQuery) {
  return request.get<Pg<AiPromptListItem>>('/prompt/page', params as Record<string, unknown>)
}

export function getPrompt(id: Id) {
  return request.get<AiPrompt>(`/prompt/${id}`)
}

export function createPrompt(data: AiPrompt) {
  return request.post<boolean>('/prompt', data)
}

export function updatePrompt(data: AiPrompt) {
  return request.put<boolean>('/prompt', data)
}

export function removePrompt(id: Id) {
  return request.delete<boolean>(`/prompt/${id}`)
}
