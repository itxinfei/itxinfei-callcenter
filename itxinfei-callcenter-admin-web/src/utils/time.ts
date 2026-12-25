// 时间展示统一口径：列表一律 `MM-DD HH:mm`，详情用 `yyyy-MM-dd HH:mm:ss`。
// 后端 LocalDateTime 可能序列化成 [2026,8,14,11,22,19]，也可能是 '2026-08-14T11:22:19' 或带空格，这里一起兜住。

type TimeValue = string | number | number[] | null | undefined

const pad = (value?: number) => String(value ?? 0).padStart(2, '0')

function toDate(value: TimeValue): Date | null {
  if (value === null || value === undefined || value === '') return null
  if (Array.isArray(value)) {
    const [y, mo, d, h, mi, s] = value
    if (!y) return null
    return new Date(y, (mo ?? 1) - 1, d ?? 1, h ?? 0, mi ?? 0, s ?? 0)
  }
  const text = String(value).trim()
  if (!text) return null
  const parsed = new Date(text.includes('T') ? text : text.replace(' ', 'T'))
  return Number.isNaN(parsed.getTime()) ? null : parsed
}

/** 列表：11-27 19:52 */
export function formatListTime(value: TimeValue): string {
  const date = toDate(value)
  if (!date) return '—'
  return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

/** 详情：2026-11-27 19:52:59 */
export function formatFullTime(value: TimeValue, fallback = '—'): string {
  const date = toDate(value)
  if (!date) return fallback
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

/**
 * 日期范围选择器的值格式（唯一真源）。
 *
 * el-date-picker 配了 value-format 后，v-model 拿到的就是字符串而不是 Date/dayjs 对象
 * （ant-design-vue 迁移后行为变化点），请求参数 beginTime/endTime、createTime_dategt/lt
 * 都按字符串直传后端。报表与系统日志两处共用这里的常量，避免各页再拼一遍格式串。
 */
export const DATE_RANGE_DAY = 'YYYY-MM-DD'
export const DATE_RANGE_DATETIME = 'YYYY-MM-DD HH:mm:ss'
