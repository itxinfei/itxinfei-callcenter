// 质检页与抽出的覆盖层共用：时间展示口径与原 index.vue 完全一致（10-13 位数字串按毫秒时间戳解析）。
import dayjs from 'dayjs'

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
