import { systemRequest } from '@/utils/request'
import type { Id, Pg } from './types'

/**
 * 字典类型节点。
 * 后端直接返回 hutool Tree，显示名字段是 dictTypeName（没有 name），
 * 顶层 parentId 为 -1，hasChildren 表示是否还有下级类型。
 */
export interface DictTypeNode {
  id?: Id
  parentId?: Id
  dictTypeName: string
  dictTypeCode: string
  note?: string | null
  /** 是否允许删除，false 时后端 removeByIdsDel 会跳过该条 */
  delEnabled?: boolean | null
  isTree?: boolean | null
  sortNum?: number | null
  hasChildren?: boolean
  children?: DictTypeNode[]
}

/** 字典项，字段与 tb_core_dict 对齐 */
export interface DictItem {
  id?: Id
  dictTypeCode: string
  code: string
  name: string
  /** 语言编码，取值来自 YYZL 字典（zh-CN 中文 / en-US 英文） */
  locale?: string
  isStop?: boolean
  note?: string | null
  sortNum?: number | null
  parentId?: Id | null
  dictLevel?: number | null
  /** 后端 @Dict 回填的语言名称，如 {locale: "中文"} */
  params?: { locale?: string }
  createTime?: string
  hasChildren?: boolean
  parentName?: string | null
}

export interface DictQuery {
  dictTypeCode_eq: string
  pageNum?: number
  pageSize?: number
  /** 与 name 同时传后端是 AND 关系，只能二选一 */
  code?: string
  name?: string
}

export function listDictTypeTree() {
  return systemRequest.get<DictTypeNode[]>('/core/dict/dictTypeTree')
}

export function getDictType(id: Id) {
  return systemRequest.get<DictTypeNode>(`/core/dict/getDictType/${id}`)
}

export function addDictType(data: Partial<DictTypeNode>) {
  return systemRequest.post<Id>('/core/dict/add', data)
}

export function updateDictType(data: Partial<DictTypeNode>) {
  return systemRequest.put<boolean>('/core/dict/update', data)
}

export function deleteDictTypes(ids: string) {
  return systemRequest.delete<boolean>('/core/dict/deleteDictType', { ids })
}

export function pageDictItems(params: DictQuery) {
  return systemRequest.get<Pg<DictItem>>('/core/dict/listByType', params as unknown as Record<string, unknown>)
}

export function getDictItem(id: Id) {
  return systemRequest.get<DictItem>(`/core/dict/getDict/${id}`)
}

export function saveDict(data: DictItem) {
  return systemRequest.post<Id>('/core/dict/saveDict', data)
}

/**
 * 停用 / 启用字典项。
 * 后端参数是 @RequestSingleBody Boolean status，必须是 {"status": true} 这样带字段名的对象，
 * 直接传裸 true 会解析成 null 并触发 is_stop cannot be null。
 */
export function stopDict(id: Id, status: boolean) {
  return systemRequest.post<boolean>(`/core/dict/stopDict/${id}`, { status })
}

export function deleteDicts(ids: string) {
  return systemRequest.delete<boolean>('/core/dict/deleteDict', { ids })
}
