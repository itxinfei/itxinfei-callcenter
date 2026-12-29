import dayjs from 'dayjs'

/** 流程更新时间展示：空值给短横，非法值原样返回 */
export function formatTime(value?: string) {
  if (!value) return '—'
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm:ss') : value
}
