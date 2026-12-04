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

/** 主管强制挂断指定通道上的 AI 实时会话 */
export function hangupRealtimeSession(channel: string) {
  return request.post<boolean>(`/monitor/session/hangup?channel=${encodeURIComponent(channel)}`)
}

/** 技能组队列大屏行：实时监控的成员/可接听数 + 今日排队指标（call_queue_event 口径） */
export interface WallboardQueue {
  skillId?: Id
  queueName: string
  showName: string
  members: number
  paused: number
  available: number
  /** 此刻排队人数（AMI QueueStatus 实时；未采集为 null） */
  waiting?: number | null
  /** 此刻最长等待秒数（AMI QueueStatus 实时；未采集为 null） */
  longestWaitSeconds?: number | null
  total: number
  answered: number
  abandoned: number
  answerRate: number
  abandonRate: number
  avgWaitSeconds: number
  serviceLevel: number
}

/** 今日话务指标，来自 SLA 报表聚合；没有事件时全 0 */
export interface WallboardToday {
  queueJoins: number
  answered: number
  abandoned: number
  answerRate: number
  abandonRate: number
  avgWaitSeconds: number
  avgAbandonSeconds: number
  serviceLevel: number
  /** 全队列此刻排队总人数（实时采集关闭时为 null） */
  totalWaiting?: number | null
  /** 全队列此刻最长等待秒数（实时采集关闭时为 null） */
  longestWaitSeconds?: number | null
  /** 实时排队数据是否已采集到（false 时排队相关字段一律「—」） */
  collected: boolean
}

export interface Wallboard {
  generatedAt: string
  summary: WorkbenchSummary
  seats: WorkbenchSeat[]
  queues: WallboardQueue[]
  sessions: RealtimeSession[]
  sessionCount: number
  today: WallboardToday
}

/** 实时大屏快照：只读，15 秒轮询 */
export function fetchWallboard() {
  return request.get<Wallboard>('/monitor/wallboard')
}
