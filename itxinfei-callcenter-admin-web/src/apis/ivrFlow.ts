import { Request } from '@/utils/request'
import type { Id, Pg } from './types'

/** IVR 流程编排接口，挂在 itxinfei-callcenter-aster */
const request = new Request({ baseURL: '/api/itxinfei-callcenter-aster' })

export type IvrNode = Record<string, unknown> & {
  code?: string
  name?: string
  type?: string
  nextNode?: string
}

export interface IvrFlowItem {
  id: Id
  routeCode: string
  routeName: string
  callingReg?: string
  calledReg?: string
  process: number
  priority: number
  status: boolean
  type: number
  updateTime?: string
}

export interface IvrFlowDetail extends IvrFlowItem {
  createTime?: string
  flow: IvrNode[]
}

export interface IvrFlowSave {
  id?: Id
  routeCode: string
  routeName: string
  callingReg?: string
  calledReg?: string
  process: number
  priority: number
  status: boolean
  type: number
  flow: IvrNode[]
}

export interface IvrFlowQuery {
  routeCode?: string
  routeName?: string
  process?: number
  type?: number
  status?: boolean
  pageNum?: number
  pageSize?: number
}

export function pageIvrFlows(params: IvrFlowQuery) {
  return request.get<Pg<IvrFlowItem>>('/ivr-flow/page', params as Record<string, unknown>)
}

export function getIvrFlow(id: Id) {
  return request.get<IvrFlowDetail>(`/ivr-flow/${id}`)
}

export function createIvrFlow(data: IvrFlowSave) {
  return request.post<Id>('/ivr-flow', data)
}

export function updateIvrFlow(data: IvrFlowSave) {
  return request.put<boolean>('/ivr-flow', data)
}

export function changeIvrFlowStatus(id: Id, status: boolean) {
  return request.post<boolean>(`/ivr-flow/${id}/status?status=${status}`)
}

export function deleteIvrFlow(id: Id) {
  return request.delete<boolean>(`/ivr-flow/${id}`)
}
