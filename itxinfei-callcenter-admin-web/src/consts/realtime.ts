import { XF_STATUS_COLOR } from './status'

/**
 * AI 实时会话阶段：唯一来源，工作台「实时会话」与实时监控页共用。
 * 阶段值来自后端 SessionPhase，避免两处各写一套中文。
 */
export const PHASE_LABEL: Record<string, string> = {
  CONVERSING: '对话中',
  TRANSFER_ANNOUNCING: '转人工播报',
  TRANSFERRING: '转人工中',
  RESUMING: '回切中',
  CLOSING: '收尾中',
  HANGUP: '挂机中',
  TERMINATED: '已结束'
}

/** 未知阶段原样显示，不吞成「—」，方便现场排查 */
export function phaseLabel(value?: string | null) {
  if (!value) return '—'
  return PHASE_LABEL[value] ?? value
}

/** 对话中=蓝（进行中），转人工/回切=橙（待处理），收尾/结束=灰（已结束） */
export function phaseTone(value?: string | null): keyof typeof XF_STATUS_COLOR {
  if (value === 'CONVERSING') return 'running'
  if (value && (value.startsWith('TRANSFER') || value === 'RESUMING')) return 'pending'
  return 'inactive'
}
