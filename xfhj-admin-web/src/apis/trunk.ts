import request from '@/utils/request'
import type { Pg } from './types'

/** 用途：1 呼入、2 呼出、3 双向 */
export const TRUNK_TYPE_OPTIONS = [
  { label: '呼入', value: 1 },
  { label: '呼出', value: 2 },
  { label: '双向', value: 3 }
]

/** 对接方式：1 IP 对接、2 账号认证 */
export const TRUNK_CONNECT_OPTIONS = [
  { label: 'IP 对接', value: 1 },
  { label: '账号认证', value: 2 }
]

export const TRUNK_TRANSPORT_OPTIONS = [
  { label: 'UDP', value: 'udp' },
  { label: 'TCP', value: 'tcp' },
  { label: 'TLS', value: 'tls' }
]

export interface CallTrunk {
  id?: number
  name: string
  trunkType?: number
  connectType?: number
  host: string
  port?: number
  transport?: string
  lineNumber?: string
  authUsername?: string
  authPassword?: string
  fromUser?: string
  fromDomain?: string
  prefix?: string
  addZero?: boolean
  maxContacts?: number
  waitAnswerSeconds?: number
  description?: string
  enabled?: boolean
  /** 后端派生：trunk_<id>，路由目标值用它 */
  endpoint?: string
}

export interface TrunkQuery {
  name?: string
  host?: string
  trunkType?: number
  connectType?: number
  enabled?: boolean
  pageNum?: number
  pageSize?: number
}

export function pageTrunks(params: TrunkQuery) {
  return request.get<Pg<CallTrunk>>('/trunk/page', params as Record<string, unknown>)
}

export function listTrunks() {
  return request.get<CallTrunk[]>('/trunk/list')
}

export function createTrunk(data: CallTrunk) {
  return request.post<boolean>('/trunk', data)
}

export function updateTrunk(data: CallTrunk) {
  return request.put<boolean>('/trunk', data)
}

export function removeTrunk(id: number) {
  return request.delete<boolean>(`/trunk/${id}`)
}

export function changeTrunkEnabled(id: number, enabled: boolean) {
  return request.post<boolean>(`/trunk/${id}/enabled`, undefined, { params: { enabled } })
}

export function syncTrunk(id: number) {
  return request.post<boolean>(`/trunk/${id}/sync`)
}
