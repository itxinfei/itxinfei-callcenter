import { systemRequest } from '@/utils/request'
import type { Id, Pg } from './types'

/** 系统参数，对应 tb_core_param */
export interface SystemParam {
  id?: Id
  /** 参数编码，代码里按它读取（如 ITXINFEI_CALLCENTER_IS_REGISTER） */
  code: string
  /** 参数名称 */
  name: string
  /** 参数值 */
  value: string
  note?: string | null
  createUser?: Id
  createTime?: string
}

export interface SystemParamQuery {
  code?: string
  name?: string
  value?: string
  pageNum?: number
  pageSize?: number
}

/**
 * 分页列表。
 * <br/>
 * 后端 ParamsController 收的是 Map，支持 code/name/value 精确条件。
 */
export function pageParams(params: SystemParamQuery) {
  return systemRequest.get<Pg<SystemParam>>('/core/param/list', params as Record<string, unknown>)
}

export function getParam(id: Id) {
  return systemRequest.get<SystemParam>(`/core/param/queryById/${id}`)
}

export function addParam(data: Partial<SystemParam>) {
  return systemRequest.post<Id>('/core/param/add', data)
}

export function updateParam(data: Partial<SystemParam>) {
  return systemRequest.put<boolean>('/core/param/update', data)
}

/** ids 支持逗号分隔的多个 */
export function deleteParams(ids: string) {
  return systemRequest.delete<boolean>('/core/param/delete', { ids })
}
