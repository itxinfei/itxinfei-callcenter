import dayjs from 'dayjs'
import {
  CALL_OUT_TYPE_OPTIONS,
  CALL_STATE_OPTIONS,
  CALL_TYPE_OPTIONS,
  HANGUP_STATE_OPTIONS,
  MESSAGE_TYPE_OPTIONS,
  TRANSCRIPT_STATUS_OPTIONS,
  amdTag,
  type CdrDetail,
  type CdrRecord
} from '@/apis/cdr'

/** 与后端口径一致：连续两轮几乎同话才算一次重复，>0 就是念稿 */
export function isRepeated(record: CdrRecord) {
  return (record.repeatCount ?? 0) > 0
}

export function transcriptStatusLabel(status?: number) {
  return TRANSCRIPT_STATUS_OPTIONS.find((item) => item.value === status)?.label ?? '—'
}

export function transcriptStatusColor(status?: number) {
  if (status === 1) return 'green'
  if (status === 2) return 'red'
  return 'orange'
}

export function typeLabel(value?: number) {
  return CALL_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? '—'
}

export function outTypeLabel(value?: number) {
  return CALL_OUT_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? ''
}

export function stateLabel(value?: number) {
  return CALL_STATE_OPTIONS.find((item) => item.value === value)?.label ?? '—'
}

export function hangupLabel(value?: number) {
  return HANGUP_STATE_OPTIONS.find((item) => item.value === value)?.label ?? '—'
}

/** 状态列副行只在挂断标签/原因/AMD 任一存在时渲染，避免空行占高 */
export function hasHangupExtra(record: CdrRecord) {
  return Boolean(record.hangupState || record.hangupCause || amdTag(record.amdStatus))
}

export function showHangupTag(record: CdrRecord) {
  return Boolean(record.hangupState)
}

export function messageTypeLabel(value?: number) {
  return MESSAGE_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? '—'
}

export function stateColor(value?: number) {
  if (value === 2 || value === 102) return 'green'
  if (value === 1 || value === 101) return 'blue'
  if (value === 3) return 'orange'
  return 'default'
}

export function hangupColor(value?: number) {
  if (value === 1000) return 'green'
  /** 机器应答：接通了但对面是留言信箱/传真，按未触达处理，标红提示 */
  if (value === 1003) return 'red'
  if (value === 9999) return 'red'
  if (value === 1001) return 'default'
  return 'orange'
}

/** 后端 CallInfoDO 的时间字段是 java.util.Date，会序列化成毫秒时间戳，不能直接交给 dayjs 当字符串解析 */
export function parseCallTime(value?: string | number | null) {
  if (value === undefined || value === null || value === '') return null
  const raw = typeof value === 'string' && /^\d{10,13}$/.test(value) ? Number(value) : value
  const parsed = dayjs(raw)
  return parsed.isValid() ? parsed : null
}

export function formatTime(value?: string | number) {
  if (!value) return '—'
  const parsed = parseCallTime(value)
  return parsed ? parsed.format('YYYY-MM-DD HH:mm:ss') : String(value)
}

export function formatListTime(value?: string | number) {
  if (!value) return '—'
  const parsed = parseCallTime(value)
  return parsed ? parsed.format('MM-DD HH:mm') : String(value)
}

export function callDuration(record?: CdrRecord | CdrDetail | null) {
  const answered = parseCallTime(record?.answerTime)
  const hangup = parseCallTime(record?.hangupTime)
  if (!answered || !hangup) return '—'
  return formatSeconds(Math.max(0, hangup.diff(answered, 'second')))
}

export function formatSeconds(seconds?: number) {
  if (seconds === undefined || seconds === null) return '—'
  const min = Math.floor(seconds / 60)
  const sec = seconds % 60
  return min > 0 ? `${min}分${sec}秒` : `${sec}秒`
}

/** 成本以元为单位，单通通常只有几分几厘，4 位小数够看；再小就留 6 位，别显示成 0.0000 */
export function formatCost(cost?: number) {
  const value = cost ?? 0
  if (value <= 0) return '—'
  return value < 0.0001 ? `¥${value.toFixed(6)}` : `¥${value.toFixed(4)}`
}

/** 模型接入协议，取值来自后端 ModelDO.protocol */
export const PROTOCOL_LABELS: Record<string, string> = {
  'openai-realtime': '实时语音（OpenAI 兼容）',
  'volc-realtime': '火山实时语音',
  cascaded: '级联（ASR + 大模型 + TTS）'
}

export function protocolLabel(value?: string) {
  if (!value) return '—'
  return PROTOCOL_LABELS[value] ?? value
}
