import type { DictTypeNode } from '@/apis/systemDict'

/** 类型树摊平后的一行（节点 + 层级），层级只用于缩进样式 */
export interface FlatType {
  node: DictTypeNode
  depth: number
}

/** 字典类型表单，字段名与后端 tb_core_dict_type 对齐 */
export interface DictTypeForm {
  dictTypeName: string
  dictTypeCode: string
  parentId: string
  sortNum: number
  isTree: boolean
  delEnabled: boolean
  note: string
}

/** 字典项表单，字段名与后端 tb_core_dict 对齐 */
export interface DictItemForm {
  code: string
  name: string
  locale: string
  sortNum: number
  note: string
  isStop: boolean
}
