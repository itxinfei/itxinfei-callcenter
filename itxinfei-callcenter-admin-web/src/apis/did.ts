import request from '@/utils/request'
import type { Id, Pg } from './types'

/** 历史命名，等价于 Id：雪花 ID 超过 JS 安全整数，后端按字符串返回，提交时字符串也能被 Jackson 转成 Long */
export type LongId = Id

export interface CallDid {
  id?: LongId
  phone: string
  trunkId: LongId
  trunkName?: string
  routeId?: LongId | null
  routeName?: string
  description?: string
  enabled?: boolean
}

export interface DidQuery {
  phone?: string
  trunkId?: LongId
  routeId?: LongId
  enabled?: boolean
  pageNum?: number
  pageSize?: number
}

export interface DidCheckResult {
  allowed: boolean
  reason: string
  tenant?: string | null
  didId?: LongId | null
  routeId?: LongId | null
  routeName?: string | null
}

export function pageDids(params: DidQuery) {
  return request.get<Pg<CallDid>>('/did/page', params as Record<string, unknown>)
}

export function createDid(data: CallDid) {
  return request.post<boolean>('/did', data)
}

export function updateDid(data: CallDid) {
  return request.put<boolean>('/did', data)
}

export function removeDid(id: LongId) {
  return request.delete<boolean>(`/did/${id}`)
}

export function changeDidEnabled(id: LongId, enabled: boolean) {
  return request.post<boolean>(`/did/${id}/enabled`, undefined, { params: { enabled } })
}

/** 不发起真实呼叫，只跑与 AGI 相同的租户 / DID / 中继 / 路由校验 */
export function checkDid(params: { phone: string; endpointId: string; channelTenant?: string }) {
  return request.get<DidCheckResult>('/did/check', params)
}
