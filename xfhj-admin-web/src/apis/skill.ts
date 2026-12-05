import request from '@/utils/request'
import type { Id, Pg } from './types'

export type { Pg } from './types'

export interface SkillGroup {
  id?: Id
  name: string
  queueName?: string
  strategyType?: number
  fullBusyType?: number
  overflowType?: number
  overflowValue?: string
  timeOut?: number
  queueLength?: number
  queueVoice?: number
  /** 等待音乐类（Asterisk musiconhold.conf 类名），留空回落 httpMusic */
  musiconhold?: string
  agentVoice?: number
  description?: string
  enabled?: boolean
}

export interface SkillGroupQuery {
  name?: string
  queueName?: string
  enabled?: boolean
  pageNum?: number
  pageSize?: number
}

export interface SeatSkill {
  seatId: Id
  seatNo: string
  name: string
  extension?: string
  level?: number
  status?: number
  enabled?: boolean
}

export interface SeatSkillAssign {
  seatId: Id
  level?: number
}

/** 技能组分页：GET /skill/page */
export function pageSkillGroups(params: SkillGroupQuery) {
  return request.get<Pg<SkillGroup>>('/skill/page', params as Record<string, unknown>)
}

/** 启用中的技能组：GET /skill/list */
export function listSkillGroups() {
  return request.get<SkillGroup[]>('/skill/list')
}

/** 新增：POST /skill */
export function createSkillGroup(data: SkillGroup) {
  return request.post<boolean>('/skill', data)
}

/** 编辑：PUT /skill */
export function updateSkillGroup(data: SkillGroup) {
  return request.put<boolean>('/skill', data)
}

/** 删除：DELETE /skill/{id} */
export function removeSkillGroup(id: Id) {
  return request.delete<boolean>(`/skill/${id}`)
}

/** 启停：POST /skill/{id}/enabled */
export function changeSkillGroupEnabled(id: Id, enabled: boolean) {
  return request.post<boolean>(`/skill/${id}/enabled`, undefined, { params: { enabled } })
}

/** 技能组下坐席：GET /skill/{id}/seats */
export function listSkillSeats(id: Id) {
  return request.get<SeatSkill[]>(`/skill/${id}/seats`)
}

/** 覆盖式分配坐席：POST /skill/{id}/seats */
export function assignSkillSeats(id: Id, seats: SeatSkillAssign[]) {
  return request.post<boolean>(`/skill/${id}/seats`, seats)
}

/** 移除坐席：DELETE /skill/{id}/seats/{seatId} */
export function removeSkillSeat(id: Id, seatId: Id) {
  return request.delete<boolean>(`/skill/${id}/seats/${seatId}`)
}

/** 重推队列到 Asterisk：POST /skill/{id}/sync */
export function syncSkillGroupToAsterisk(id: Id) {
  return request.post<boolean>(`/skill/${id}/sync`)
}
