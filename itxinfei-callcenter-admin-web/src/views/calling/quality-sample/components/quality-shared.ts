import dayjs from 'dayjs'
import {
  QUALITY_DIMENSIONS,
  QUALITY_LEVEL_COLORS,
  QUALITY_LEVEL_LABELS,
  type QualitySample,
  type QualitySampleItem
} from '@/apis/quality'

/** 抽检任务状态：0 待执行 / 1 已执行 */
export const STATUS_OPTIONS = [
  { label: '待执行', value: 0 },
  { label: '已执行', value: 1 }
]

/** 抽检时间格式：无效时间原样展示，缺失给 — */
export function formatTime(value?: string) {
  if (!value) return '—'
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm') : String(value)
}

export function rangeText(row: QualitySample) {
  if (!row.beginTime && !row.endTime) return '—'
  return `${formatTime(row.beginTime)} ~ ${formatTime(row.endTime)}`
}

export function levelLabel(value?: number) {
  return QUALITY_LEVEL_LABELS[Number(value)] ?? '—'
}

export function levelColor(value?: number) {
  return QUALITY_LEVEL_COLORS[Number(value)] ?? 'default'
}

/** 五维紧凑显示：服务/业务/规范/情绪/记录 顺序固定；悬停与移动端长文给全称 */
export function dimensionText(item: QualitySampleItem) {
  return [item.scoreService, item.scoreBusiness, item.scoreStandard, item.scoreEmotion, item.scoreRecord]
    .map((value) => (value === undefined || value === '' ? '—' : value))
    .join('/')
}

export function dimensionTitle(item: QualitySampleItem) {
  const values = dimensionText(item).split('/')
  return QUALITY_DIMENSIONS.map((dim, index) => `${dim.label} ${values[index] ?? '—'}`).join(' · ')
}

/** 复核改分的五个维度，顺序与 QUALITY_DIMENSIONS 对齐 */
export const SCORE_FIELDS = ['scoreService', 'scoreBusiness', 'scoreStandard', 'scoreEmotion', 'scoreRecord'] as const
export const reviewRows = SCORE_FIELDS.map((field, index) => ({ field, label: QUALITY_DIMENSIONS[index].label }))
