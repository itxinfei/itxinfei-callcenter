import { TRUNK_CONNECT_OPTIONS, TRUNK_TRANSPORT_OPTIONS, TRUNK_TYPE_OPTIONS } from '@/apis/trunk'

/** 列表筛选条件：在 API 的 TrunkQuery 上补齐必填分页字段，供 usePagedList 使用 */
export interface TrunkListQuery {
  name: string
  host: string
  trunkType?: number
  connectType?: number
  enabled?: boolean
  pageNum: number
  pageSize: number
}

/**
 * 端点标识由后端 CallTrunkDO.getEndpoint() 派生成 trunk_<id>。
 * 接口没返回时前端按同一规则兜底，避免这一列整列空白、被误判成字段没接。
 */
export function endpointLabel(record: { id?: string | number; endpoint?: string }) {
  return record.endpoint || `trunk_${record.id}`
}

export const TRUNK_ENABLED_OPTIONS = [
  { label: '启用', value: true },
  { label: '停用', value: false }
]

export function typeLabel(value?: number) {
  return TRUNK_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? '双向'
}

export function connectLabel(value?: number) {
  return TRUNK_CONNECT_OPTIONS.find((item) => item.value === value)?.label ?? 'IP 对接'
}

export function transportLabel(value?: string) {
  return TRUNK_TRANSPORT_OPTIONS.find((item) => item.value === value)?.label ?? value ?? 'UDP'
}
