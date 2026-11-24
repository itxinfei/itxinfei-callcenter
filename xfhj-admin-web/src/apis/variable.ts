import request from '@/utils/request'
import type { Id, Pg } from './types'

export const VARIABLE_TYPE_OPTIONS = [
  { label: '字符串', value: 'string' },
  { label: '数字', value: 'number' },
  { label: '日期', value: 'date' },
  { label: '日期时间', value: 'datetime' }
]

export const VARIABLE_TYPE_LABELS: Record<string, string> = {
  string: '字符串',
  number: '数字',
  date: '日期',
  datetime: '日期时间'
}

export const VARIABLE_METHOD_OPTIONS = [
  { label: 'GET', value: 'GET' },
  { label: 'POST', value: 'POST' },
  { label: 'PUT', value: 'PUT' },
  { label: 'DELETE', value: 'DELETE' },
  { label: 'PATCH', value: 'PATCH' },
  { label: 'HEAD', value: 'HEAD' },
  { label: 'OPTIONS', value: 'OPTIONS' }
]

/** variable_info 数组元素：从响应 JSON 的 value 路径取值，按 type 转换后以 label 作为占位符字段 */
export interface VariableField {
  label: string
  value: string
  type: string
}

export interface VariableRow {
  id: Id
  name: string
  url: string
  method: string
  status?: boolean
  createTime?: string
  createUser?: Id
  createUserName?: string
}

export interface VariableDetail extends VariableRow {
  headers?: Record<string, string> | null
  forms?: Record<string, unknown> | null
  variableInfo?: VariableField[] | null
}

export interface VariableQuery {
  name?: string
  status?: boolean
  pageNum?: number
  pageSize?: number
}

export interface VariablePayload {
  id?: Id
  name: string
  url: string
  method: string
  headers?: Record<string, string>
  forms?: Record<string, unknown>
  variableInfo: VariableField[]
  status: boolean
}

export function pageAgentVariables(params: VariableQuery) {
  return request.get<Pg<VariableRow>>('/agent-variable/page', params as Record<string, unknown>)
}

export function getAgentVariable(id: Id) {
  return request.get<VariableDetail>(`/agent-variable/${id}`)
}

export function createAgentVariable(data: VariablePayload) {
  return request.post<boolean>('/agent-variable', data)
}

export function updateAgentVariable(data: VariablePayload) {
  return request.put<boolean>('/agent-variable', data)
}

export function removeAgentVariable(id: Id) {
  return request.delete<boolean>(`/agent-variable/${id}`)
}

export function changeAgentVariableStatus(id: Id, status: boolean) {
  return request.post<boolean>(`/agent-variable/${id}/status`, undefined, { params: { status } })
}
