import request from '@/utils/request'
import type { Pg } from './types'

/** 路由方向：1 呼入、2 呼出 */
export const ROUTE_DIRECTION_OPTIONS = [
  { label: '呼入', value: 1 },
  { label: '呼出', value: 2 }
]

/** 路由目标类型：1 坐席、2 外呼、3 SIP、4 技能组、5 放音、6 IVR */
export const ROUTE_TARGET_OPTIONS = [
  { label: '坐席', value: 1 },
  { label: '外呼中继', value: 2 },
  { label: 'SIP 地址', value: 3 },
  { label: '技能组', value: 4 },
  { label: '放音', value: 5 },
  { label: 'IVR 流程', value: 6 }
]

/** 目标值需要选已有对象的类型：坐席、外呼中继、技能组、放音 */
export const ROUTE_TARGET_SELECT_TYPES = [1, 2, 4, 5]

export interface CallRoute {
  id?: number
  name: string
  routeNum: string
  type?: number
  level?: number
  scheduleId?: number | null
  routeType?: number
  routeValue: string
  description?: string
  enabled?: boolean
}

export interface RouteQuery {
  name?: string
  routeNum?: string
  type?: number
  routeType?: number
  enabled?: boolean
  pageNum?: number
  pageSize?: number
}

export function pageRoutes(params: RouteQuery) {
  return request.get<Pg<CallRoute>>('/route/page', params as Record<string, unknown>)
}

export function getRoute(id: number) {
  return request.get<CallRoute>(`/route/${id}`)
}

export function createRoute(data: CallRoute) {
  return request.post<boolean>('/route', data)
}

export function updateRoute(data: CallRoute) {
  return request.put<boolean>('/route', data)
}

export function removeRoute(id: number) {
  return request.delete<boolean>(`/route/${id}`)
}

export function changeRouteEnabled(id: number, enabled: boolean) {
  return request.post<boolean>(`/route/${id}/enabled`, undefined, { params: { enabled } })
}

/** 试算：按号码与方向返回命中的路由，无命中 data 为空 */
export function matchRoute(number: string, type: number) {
  return request.get<CallRoute | null>('/route/match', { number, type })
}
