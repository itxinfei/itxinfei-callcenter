// 语音页抽出的表格 / 移动端卡片共用展示口径，与原 index.vue 完全一致。
import { VOICE_PURPOSE_OPTIONS } from '@/apis/voice'

export function purposeLabel(value?: number) {
  return VOICE_PURPOSE_OPTIONS.find((item) => item.value === value)?.label ?? '通用'
}

export function formatDuration(value?: number) {
  if (value === undefined || value === null) return '—'
  const seconds = Math.round(value / 1000)
  const min = Math.floor(seconds / 60)
  const sec = seconds % 60
  return min > 0 ? `${min}分${sec}秒` : `${sec}秒`
}
