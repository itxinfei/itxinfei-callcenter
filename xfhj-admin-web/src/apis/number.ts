import request from '@/utils/request'
import type { Pg } from './types'

/** 号码类型：1 主叫显号、2 被叫显号 */
export const NUMBER_TYPE_OPTIONS = [
  { label: '主叫显号', value: 1 },
  { label: '被叫显号', value: 2 }
]

/** 号码池取号策略：1 随机、2 轮询 */
export const NUMBER_POOL_TYPE_OPTIONS = [
  { label: '随机', value: 1 },
  { label: '轮询', value: 2 }
]

export interface CallNumber {
  id?: number
  phone: string
  type?: number
  area?: string
  enabled?: boolean
}

export interface NumberQuery {
  phone?: string
  type?: number
  enabled?: boolean
  pageNum?: number
  pageSize?: number
}

export interface NumberPool {
  id?: number
  name: string
  type?: number
  description?: string
  enabled?: boolean
}

export interface NumberPoolQuery {
  name?: string
  type?: number
  enabled?: boolean
  pageNum?: number
  pageSize?: number
}

export interface NumberPoolRel {
  numberId: number
  phone: string
  type?: number
  area?: string
  weight?: number
  enabled?: boolean
}

export interface NumberPoolRelAssign {
  numberId: number
  weight?: number
}

export interface NumberPoolNext {
  numberId: number
  phone: string
  area?: string
  poolId?: number
  poolType?: number
}

/* ------------------------------- 号码 ------------------------------- */
export function pageNumbers(params: NumberQuery) {
  return request.get<Pg<CallNumber>>('/number/page', params as Record<string, unknown>)
}

export function createNumber(data: CallNumber) {
  return request.post<boolean>('/number', data)
}

export function updateNumber(data: CallNumber) {
  return request.put<boolean>('/number', data)
}

export function removeNumber(id: number) {
  return request.delete<boolean>(`/number/${id}`)
}

export function changeNumberEnabled(id: number, enabled: boolean) {
  return request.post<boolean>(`/number/${id}/enabled`, undefined, { params: { enabled } })
}

/* ------------------------------ 号码池 ------------------------------ */
export function pageNumberPools(params: NumberPoolQuery) {
  return request.get<Pg<NumberPool>>('/number-pool/page', params as Record<string, unknown>)
}

export function listNumberPools() {
  return request.get<NumberPool[]>('/number-pool/list')
}

export function createNumberPool(data: NumberPool) {
  return request.post<boolean>('/number-pool', data)
}

export function updateNumberPool(data: NumberPool) {
  return request.put<boolean>('/number-pool', data)
}

export function removeNumberPool(id: number) {
  return request.delete<boolean>(`/number-pool/${id}`)
}

export function changeNumberPoolEnabled(id: number, enabled: boolean) {
  return request.post<boolean>(`/number-pool/${id}/enabled`, undefined, { params: { enabled } })
}

export function listNumberPoolNumbers(id: number) {
  return request.get<NumberPoolRel[]>(`/number-pool/${id}/numbers`)
}

export function assignNumberPoolNumbers(id: number, numbers: NumberPoolRelAssign[]) {
  return request.post<boolean>(`/number-pool/${id}/numbers`, numbers)
}

export function removeNumberPoolNumber(id: number, numberId: number) {
  return request.delete<boolean>(`/number-pool/${id}/numbers/${numberId}`)
}

/** 取下一个外显号码：GET /number-pool/{id}/next */
export function nextNumberFromPool(id: number) {
  return request.get<NumberPoolNext>(`/number-pool/${id}/next`)
}
