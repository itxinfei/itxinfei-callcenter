import request from '@/utils/request'
import type { Id, Pg } from './types'

/** 用户画像模版；template 是提示词片段，name 是姓名占位符（形如 ${变量ID.姓名}） */
export interface ProfileRow {
  id: Id
  title: string
  template?: string | null
  name?: string | null
  enabled?: boolean
  createTime?: string
  updateTime?: string
}

export interface ProfileQuery {
  title?: string
  enabled?: boolean
  pageNum?: number
  pageSize?: number
}

export interface ProfilePayload {
  id?: Id
  title: string
  template: string
  name?: string
  enabled: boolean
}

export function pageAgentProfiles(params: ProfileQuery) {
  return request.get<Pg<ProfileRow>>('/agent-profile/page', params as Record<string, unknown>)
}

export function getAgentProfile(id: Id) {
  return request.get<ProfileRow>(`/agent-profile/${id}`)
}

export function createAgentProfile(data: ProfilePayload) {
  return request.post<boolean>('/agent-profile', data)
}

export function updateAgentProfile(data: ProfilePayload) {
  return request.put<boolean>('/agent-profile', data)
}

export function removeAgentProfile(id: Id) {
  return request.delete<boolean>(`/agent-profile/${id}`)
}

export function changeAgentProfileEnabled(id: Id, enabled: boolean) {
  return request.post<boolean>(`/agent-profile/${id}/enabled`, undefined, { params: { enabled } })
}

export interface ProfilePreviewResult {
  template?: string
  rendered?: string
  placeholders: string[]
  unresolved: string[]
  namePlaceholder?: string | null
  nameValue?: string
}

/** 渲染预览：取不到的占位符按运行期口径显示「无」 */
export function previewAgentProfile(id: Id, variables?: Record<string, unknown>) {
  return request.post<ProfilePreviewResult>(`/agent-profile/${id}/preview`, { variables: variables ?? {} })
}
