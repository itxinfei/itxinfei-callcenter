/** 工作台通用格式化：弹屏、坐席行与移动卡片共用，避免父子各写一遍 */
export function tagList(tags?: string) {
  if (!tags) return []
  return tags
    .split(',')
    .map((item) => item.trim())
    .filter((item) => item)
}

/** 百分比字段缺失时给占位符，避免出现 undefined% */
export function pct(value?: number | null) {
  return value == null ? '—' : `${value}%`
}

export function formatTime(value?: string) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${date.getMonth() + 1}-${date.getDate()} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function formatSeconds(seconds?: number) {
  const total = Math.max(0, Math.round(seconds || 0))
  const hour = Math.floor(total / 3600)
  const minute = Math.floor((total % 3600) / 60)
  const second = String(total % 60).padStart(2, '0')
  return hour > 0 ? `${hour}:${minute.toString().padStart(2, '0')}:${second}` : `${minute}:${second}`
}
