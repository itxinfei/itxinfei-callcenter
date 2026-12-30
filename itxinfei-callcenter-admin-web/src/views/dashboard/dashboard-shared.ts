import dayjs from 'dayjs'
import { CALL_TYPE_OPTIONS, HANGUP_STATE_OPTIONS, type CdrHourlyStat, type CdrRecord } from '@/apis/cdr'
import type { RealtimeSession } from '@/apis/monitor'
import { TRUNK_TYPE_OPTIONS, type CallTrunk } from '@/apis/trunk'

/**
 * 看板纯函数层：格式化、文案口径、各区块行数据加工。
 * 不依赖 Vue 响应式，输入什么算什么——页面与子组件只负责取数与渲染。
 */

/** 线路 = 中继，带今日呼叫量 */
export type LineRow = CallTrunk & {
  todayTotal: number
  todayAnswered: number
  todayMissed: number
  todayAvg: number
  todayRate: number | null
}

export interface DashboardCallSummary {
  total: number
  answered: number
  inbound: number
  outbound: number
  inner: number
  transfer: number
  ai: number
  answerRate: number
  aiRate: number
  avgSeconds: number
  hourly: CdrHourlyStat[]
}

export interface DashboardSeatSummary {
  total: number
  online: number
  idle: number
  busy: number
  rest: number
  afterCall: number
}

export interface DashboardQueueLite {
  skillId: string | number
  queueName: string
  showName: string
  members: number
  available: number
  paused: number
}

export interface DashboardLiveOverview {
  sessions: number
  queues: DashboardQueueLite[]
}

export interface DashboardResourceSummary {
  trunk: number
  trunkEnabled: number
  number: number
  did: number
  skill: number
  outboundRunning: number
}

/** 每个数据源单独记可用性，接口失败时显示「—」而不是假 0 */
export interface DashboardSourceOk {
  calls: boolean
  monitor: boolean
  seats: boolean
  users: boolean
  tenants: boolean
  trunks: boolean
  numbers: boolean
  dids: boolean
  skills: boolean
  routes: boolean
  flows: boolean
  outbound: boolean
  recent: boolean
  ai: boolean
}

/* ------------------------------ 格式化与文案 ------------------------------ */

export function formatCount(value?: number | null) {
  if (value === null || value === undefined || Number.isNaN(value)) return '—'
  return Number(value).toLocaleString('zh-CN')
}

export function formatRate(value?: number | null) {
  if (value === null || value === undefined || Number.isNaN(value)) return '—'
  return `${Number(value).toFixed(1)}%`
}

export function formatDuration(seconds?: number) {
  if (!seconds || seconds < 0) return '00:00'
  const minute = Math.floor(seconds / 60)
  const second = Math.floor(seconds % 60)
  return `${String(minute).padStart(2, '0')}:${String(second).padStart(2, '0')}`
}

export function trunkTypeLabel(value?: number) {
  return TRUNK_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? '双向'
}

export function callTypeLabel(value?: number) {
  return CALL_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? '—'
}

/**
 * 与话单页同一口径：先看通话状态，state < 10 一律没挂断（3 是保持）。
 * 之前先判 hangupTime 会把「卡在保持」的异常话单显示成「已挂断」，和话单页对不上。
 */
export function callResultLabel(record: CdrRecord) {
  const state = record.state ?? 0
  if (state < 10) return state === 3 ? '保持中' : '通话中'
  return HANGUP_STATE_OPTIONS.find((item) => item.value === record.hangupState)?.label ?? '已挂断'
}

/** CallInfoDO 的时间字段是 Date，后端按毫秒时间戳返回；数字字符串也要先还原再解析 */
export function parseCallTime(value?: string | number | null) {
  if (value === undefined || value === null || value === '') return null
  const raw = typeof value === 'string' && /^\d{10,13}$/.test(value) ? Number(value) : value
  const parsed = dayjs(raw)
  return parsed.isValid() ? parsed : null
}

export function callTimeLabel(value?: string | number) {
  const parsed = parseCallTime(value)
  return parsed ? parsed.format('HH:mm:ss') : '—'
}

export function callDuration(record: CdrRecord) {
  const answered = parseCallTime(record.answerTime)
  const hangup = parseCallTime(record.hangupTime)
  if (!answered || !hangup) return '—'
  const seconds = hangup.diff(answered, 'second')
  return seconds >= 0 ? formatDuration(seconds) : '—'
}

/* ------------------------------ 区块行数据加工 ------------------------------ */

export interface GlanceRow {
  key: string
  label: string
  value: string
  sub: string
  to: string
}

/** 顶部概览条：六个跨域数字，点哪块进哪页 */
export function buildGlance(input: {
  calls: DashboardCallSummary
  seat: DashboardSeatSummary
  live: DashboardLiveOverview
  callsOk: boolean
  monitorOk: boolean
}): GlanceRow[] {
  const { calls: call, seat, live, callsOk: callOk, monitorOk } = input
  return [
    {
      key: 'calls',
      label: '今日通话',
      value: callOk ? formatCount(call.total) : '—',
      sub: callOk ? `呼入 ${formatCount(call.inbound)} · 呼出 ${formatCount(call.outbound)} · 内部 ${formatCount(call.inner)}` : '通话数据未取到',
      to: '/calling/cdr'
    },
    {
      key: 'rate',
      label: '接通率',
      value: callOk ? formatRate(call.answerRate) : '—',
      sub: callOk ? `接通 ${formatCount(call.answered)} 通` : '通话数据未取到',
      to: '/calling/report'
    },
    {
      key: 'avg',
      label: '平均通话时长',
      value: callOk ? formatDuration(call.avgSeconds) : '—',
      sub: '接听至挂断',
      to: '/calling/cdr'
    },
    {
      key: 'ai',
      label: 'AI 完成率',
      value: callOk ? formatRate(call.aiRate) : '—',
      sub: callOk ? `AI 独立完成 ${formatCount(call.ai)} 通` : '通话数据未取到',
      to: '/ivr/model'
    },
    {
      key: 'seat',
      label: '坐席在线',
      value: monitorOk ? `${seat.online} / ${seat.total}` : '—',
      sub: monitorOk ? `空闲 ${seat.idle} · 通话 ${seat.busy} · 小休 ${seat.rest}` : '实时状态未取到',
      to: '/calling/seat'
    },
    {
      key: 'live',
      label: '进行中会话',
      value: monitorOk ? formatCount(live.sessions) : '—',
      sub: monitorOk ? `队列 ${live.queues.length} 个` : '实时会话未取到',
      to: '/calling/monitor'
    }
  ]
}

export interface CallBarRow {
  key: string
  label: string
  value: number
  height: number
  share: string
}

/** 今日通话按类型分三根柱，柱高按峰值归一，避免小项被压成一条线 */
export function buildCallBars(calls: Pick<DashboardCallSummary, 'total' | 'inbound' | 'outbound' | 'inner'>): CallBarRow[] {
  const rows = [
    { key: 'inbound', label: '呼入', value: calls.inbound },
    { key: 'outbound', label: '呼出', value: calls.outbound },
    { key: 'inner', label: '内部通话', value: calls.inner }
  ]
  const peak = Math.max(1, ...rows.map((row) => row.value))
  return rows.map((row) => ({
    ...row,
    height: row.value > 0 ? Math.max(4, Math.round((row.value / peak) * 100)) : 0,
    share: calls.total ? formatRate((row.value / calls.total) * 100) : '—'
  }))
}

export interface SplitRow {
  key: string
  label: string
  value: number
  max: number
  rate: string
  base: string
  tone: 'primary' | 'warn'
}

/** AI 独立完成 / 转人工 两条分流，口径写在脚注，不混算 */
export function buildSplits(calls: DashboardCallSummary): SplitRow[] {
  return [
    {
      key: 'ai',
      label: 'AI 独立完成',
      value: calls.ai,
      max: calls.answered,
      rate: formatRate(calls.aiRate),
      base: '占已接听',
      tone: 'primary'
    },
    {
      key: 'transfer',
      label: '转人工',
      value: calls.transfer,
      max: calls.inbound,
      rate: calls.inbound ? formatRate((calls.transfer / calls.inbound) * 100) : '—',
      base: '占呼入',
      tone: 'warn'
    }
  ]
}

export interface TrendRow {
  hour: number
  total: number
  answered: number
  answeredHeight: number
  missedHeight: number
}

/**
 * 今日 24 小时分布：柱高按当天峰值归一，柱内下半截是已接听、上半截是未接听，
 * 一根柱同时读出「这个小时有多少通、其中接通多少」。没通话的小时柱高 0，刻度照留。
 */
export function buildTrend(hourly: CdrHourlyStat[] = []): TrendRow[] {
  const rows = hourly ?? []
  const peak = rows.reduce((max, row) => Math.max(max, row.total), 0)
  const scale = Math.max(1, peak)
  return rows.map((row) => ({
    hour: row.hour,
    total: row.total,
    answered: row.answered,
    answeredHeight: (row.answered / scale) * 100,
    missedHeight: (Math.max(0, row.missed) / scale) * 100
  }))
}

export interface TrendPeak {
  hour: number
  total: number
}

export function buildTrendPeak(hourly: CdrHourlyStat[] = []): TrendPeak {
  const rows = hourly ?? []
  return rows.reduce((best, row) => (row.total > best.total ? { hour: row.hour, total: row.total } : best), {
    hour: 0,
    total: 0
  })
}

export type SeatTone = 'success' | 'primary' | 'warn' | 'warn-soft' | 'muted'

export interface SeatRow {
  key: string
  label: string
  value: number
  tone: SeatTone
  share: string
}

/** 坐席五态，横条长度按坐席总数比，标签本身已区分状态，不靠颜色猜 */
export function buildSeatRows(seat: DashboardSeatSummary): SeatRow[] {
  const total = seat.total
  const rows: Array<{ key: string; label: string; value: number; tone: SeatTone }> = [
    { key: 'idle', label: '空闲', value: seat.idle, tone: 'success' },
    { key: 'busy', label: '通话中', value: seat.busy, tone: 'primary' },
    { key: 'rest', label: '小休', value: seat.rest, tone: 'warn' },
    { key: 'after', label: '话后处理', value: seat.afterCall, tone: 'warn-soft' },
    { key: 'offline', label: '离线', value: Math.max(0, total - seat.online), tone: 'muted' }
  ]
  return rows.map((row) => ({ ...row, share: total ? formatRate((row.value / total) * 100) : '—' }))
}

export type PhaseTone = 'primary' | 'warn' | 'warn-soft' | 'muted'

export interface PhaseGroupRow {
  key: string
  label: string
  value: number
  tone: PhaseTone
}

/** 进行中会话按阶段归并：工作台只给分布，逐条明细留在实时监控页 */
export function buildPhaseGroups(sessions: RealtimeSession[]): PhaseGroupRow[] {
  const groups = [
    { key: 'conversing', label: '对话中', phases: ['CONVERSING'], tone: 'primary' as const },
    { key: 'announcing', label: '转人工播报', phases: ['TRANSFER_ANNOUNCING'], tone: 'warn' as const },
    { key: 'transferring', label: '转人工中', phases: ['TRANSFERRING', 'RESUMING'], tone: 'warn-soft' as const },
    { key: 'closing', label: '收尾挂机', phases: ['CLOSING', 'HANGUP'], tone: 'muted' as const }
  ]
  return groups.map((group) => ({
    key: group.key,
    label: group.label,
    tone: group.tone,
    value: sessions.filter((session) => group.phases.includes(String(session.phase ?? ''))).length
  }))
}

export interface QueueRow {
  skillId: string | number
  queueName: string
  showName: string
  members: number
  available: number
}

/** 队列按「可用人最少」排在前面，管理者先看到快扛不住的那个 */
export function buildQueueRows(queues: DashboardQueueLite[], limit = 4): QueueRow[] {
  return queues
    .toSorted((left, right) => left.available - right.available || right.members - left.members)
    .slice(0, limit)
    .map((row) => ({
      skillId: row.skillId,
      queueName: row.queueName,
      showName: row.showName,
      members: row.members,
      available: row.available
    }))
}

export interface ResourceRow {
  key: string
  label: string
  note: string
  value: string
  to: string
}

export function buildResourceRows(input: {
  resources: DashboardResourceSummary
  sourceOk: DashboardSourceOk
  tenantEnabled: number
  tenantTotal: number
  tenantEntry: string
  usersTotal: number
}): ResourceRow[] {
  const { resources, sourceOk, tenantEnabled, tenantTotal, tenantEntry, usersTotal } = input
  return [
    {
      key: 'trunk',
      label: '线路',
      note: '启用 / 总数',
      value: sourceOk.trunks ? `${resources.trunkEnabled} / ${resources.trunk}` : '—',
      to: '/calling/trunk'
    },
    { key: 'number', label: '号码', note: '号码池', value: sourceOk.numbers ? formatCount(resources.number) : '—', to: '/calling/number' },
    { key: 'did', label: 'DID', note: '外线直拨', value: sourceOk.dids ? formatCount(resources.did) : '—', to: '/calling/did' },
    { key: 'skill', label: '技能组', note: '队列', value: sourceOk.skills ? formatCount(resources.skill) : '—', to: '/calling/skill' },
    {
      key: 'outbound',
      label: '外呼任务',
      note: '进行中',
      value: sourceOk.outbound ? formatCount(resources.outboundRunning) : '—',
      to: '/calling/outbound'
    },
    {
      key: 'tenant',
      label: '租户',
      note: '启用 / 总数',
      value: sourceOk.tenants ? `${tenantEnabled} / ${tenantTotal}` : '—',
      to: tenantEntry
    },
    { key: 'user', label: '后台用户', note: '账号', value: sourceOk.users ? formatCount(usersTotal) : '—', to: '/system/user' }
  ]
}

export interface OnboardingStepRow {
  key: string
  label: string
  done: boolean
  started: boolean
  why: string
  to: string
  action: string
}

/** 六步开通清单：全部用现有接口的 total/enabled，不新增后端字段 */
export function buildOnboardingSteps(input: {
  seat: DashboardSeatSummary
  seats: Array<{ extension?: string | null; enabled?: boolean | number | null }>
  resources: DashboardResourceSummary
  routeTotal: number
  flowTotal: number
  calls: Pick<DashboardCallSummary, 'total' | 'answered'>
}): OnboardingStepRow[] {
  const { seat, seats, resources, routeTotal, flowTotal, calls } = input
  const hasSeat = (seat.total || seats.length) > 0
  const boundSeat = seats.some((item) => !!item.extension && item.enabled !== false)
  const hasNumber = resources.number + resources.did > 0
  const hasRoute = routeTotal > 0 || flowTotal > 0
  const hasLine = resources.trunkEnabled > 0
  return [
    {
      key: 'trunk',
      label: '线路',
      done: hasLine,
      started: resources.trunk > 0,
      why: '没有线路，电话打不进来也打不出去',
      to: '/calling/trunk',
      action: '配线路'
    },
    {
      key: 'number',
      label: '号码 / DID',
      done: hasNumber,
      started: false,
      why: '没有号码，客户不知道拨哪个号进来',
      to: '/calling/number',
      action: '配号码'
    },
    {
      key: 'skill',
      label: '技能组',
      done: resources.skill > 0,
      started: false,
      why: '没有技能组，来电没人排队接',
      to: '/calling/skill',
      action: '建技能组'
    },
    {
      key: 'seat',
      label: '坐席分机',
      done: boundSeat,
      started: hasSeat,
      why: '坐席不绑分机，接不了电话',
      to: '/calling/seat',
      action: '建坐席'
    },
    {
      key: 'route',
      label: '路由 / IVR',
      done: hasRoute,
      started: false,
      why: '没有路由或 IVR，来电不知道去哪',
      to: '/calling/route',
      action: '配路由'
    },
    {
      key: 'call',
      label: '测试通话',
      done: calls.answered > 0,
      started: calls.total > 0,
      why: '打通一通，才知道整条链路真的通',
      to: '/calling/cdr',
      action: '看记录'
    }
  ]
}

/** 数据没取全时不判断开通状态，避免把接口失败误报成「没配置」 */
export function isOnboardingReady(sourceOk: DashboardSourceOk) {
  return (
    sourceOk.trunks &&
    (sourceOk.numbers || sourceOk.dids) &&
    sourceOk.skills &&
    sourceOk.seats &&
    (sourceOk.routes || sourceOk.flows) &&
    sourceOk.calls
  )
}
