import request from '@/utils/request'
import type { Id } from './types'
import type { WorkbenchQueue, WorkbenchSeat, WorkbenchSummary } from './seatWorkbench'

export interface RealtimeSession {
  channel: string
  agentId?: Id
  model?: string
  /** 会话阶段，如 CONVERSING / TRANSFERRING */
  phase: string
  startedAt?: string
  durationSeconds: number
  lastUserText?: string
}

export interface RealtimeMonitor {
  generatedAt: string
  summary: WorkbenchSummary
  seats: WorkbenchSeat[]
  queues: WorkbenchQueue[]
  sessions: RealtimeSession[]
  sessionCount: number
}

/** 主管实时快照：坐席/队列状态 + 进程内 AI 实时会话，10 秒轮询 */
export function fetchRealtimeMonitor() {
  return request.get<RealtimeMonitor>('/monitor/realtime')
}
