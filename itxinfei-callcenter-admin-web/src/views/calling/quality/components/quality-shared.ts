// 质检页与抽出的覆盖层共用：时间展示口径与原 index.vue 完全一致（10-13 位数字串按毫秒时间戳解析）。
import dayjs from 'dayjs'
import {
  QUALITY_LEVEL_COLORS,
  QUALITY_LEVEL_LABELS,
  QUALITY_SOURCE_COLORS,
  QUALITY_SOURCE_LABELS
} from '@/apis/quality'

/** 列表筛选条件：父页持有 reactive query，子组件按引用双向绑定 */
export interface QualityListQuery {
  callId: string
  extension: string
  level?: number
  inspector: string
  pageNum: number
  pageSize: number
}

export function levelLabel(value?: number | string) {
  if (value === undefined || value === '') return '—'
  return QUALITY_LEVEL_LABELS[Number(value)] ?? `等级 ${value}`
}

export function levelColor(value?: number | string) {
  return QUALITY_LEVEL_COLORS[Number(value)] ?? 'default'
}

/** 来源：历史记录没有 source 字段，一律按人工展示 */
export function sourceLabel(value?: number | string) {
  const key = value === undefined || value === '' ? 1 : Number(value)
  return QUALITY_SOURCE_LABELS[key] ?? '人工'
}

export function sourceColor(value?: number | string) {
  const key = value === undefined || value === '' ? 1 : Number(value)
  return QUALITY_SOURCE_COLORS[key] ?? 'default'
}

export function formatTime(value?: string | number) {
  if (!value) return '—'
  const raw = typeof value === 'string' && /^\d{10,13}$/.test(value) ? Number(value) : value
  const parsed = dayjs(raw)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm:ss') : String(value)
}

export function formatShortTime(value?: string | number) {
  if (!value) return '—'
  const raw = typeof value === 'string' && /^\d{10,13}$/.test(value) ? Number(value) : value
  const parsed = dayjs(raw)
  return parsed.isValid() ? parsed.format('MM-DD HH:mm') : String(value)
}
