import request from '@/utils/request'
import type { Id, Pg } from './types'

/** 厂商选项，与底座字典 MODEL_PROVIDER 保持一致，未知厂商可在表单里手填 */
export const MODEL_PROVIDER_OPTIONS = [
  { label: '阿里云百炼（dashscope）', value: 'dashscope' },
  { label: '火山引擎（volcengine）', value: 'volcengine' },
  { label: 'OpenAI', value: 'openai' },
  { label: 'DeepSeek', value: 'deepseek' }
]

/** 模型类型，底座字典 MODEL_TYPE 目前只有 4=多模态模型 */
export const MODEL_TYPE_OPTIONS = [{ label: '多模态模型', value: 4 }]

export const MODEL_TYPE_LABELS: Record<number, string> = {
  4: '多模态模型'
}

export interface CallModel {
  id?: Id
  name: string
  provider: string
  /** 后端列表接口经全局序列化会把数字写成字符串，这里两种都接受 */
  type?: number | string
  /** 传给模型的实际模型标识，如 qwen3.8-omni-flash-realtime */
  model: string
  url: string
  /** 列表接口不返回，详情接口才带 */
  apiKey?: string
  createUser?: Id
  createUserName?: string
  createTime?: string
}

export interface CallModelQuery {
  name?: string
  provider?: string
  type?: number
  pageNum?: number
  pageSize?: number
}

export function pageModels(params: CallModelQuery) {
  return request.get<Pg<CallModel>>('/model/page', params as Record<string, unknown>)
}

export function getModel(id: Id) {
  return request.get<CallModel>(`/model/${id}`)
}

export function createModel(data: CallModel) {
  return request.post<boolean>('/model', data)
}

export function updateModel(data: CallModel) {
  return request.put<boolean>('/model', data)
}

export function removeModel(id: Id) {
  return request.delete<boolean>(`/model/${id}`)
}

export interface ModelOption {
  id: Id
  name: string
  code?: string
}

export function listModelOptions() {
  return request.get<ModelOption[]>('/model/dropdown')
}
