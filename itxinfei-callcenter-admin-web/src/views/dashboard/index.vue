<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import dayjs from 'dayjs'
import {
  CALL_TYPE_OPTIONS,
  HANGUP_STATE_OPTIONS,
  getCdrStats,
  pageCdrRecords,
  reportCdr,
  type CdrDimensionStat,
  type CdrHourlyStat,
  type CdrRecord
} from '@/apis/cdr'
import { getAiStatus } from '@/apis/model'
import { pageSeats, type Seat } from '@/apis/seat'
import { fetchRealtimeMonitor, type RealtimeSession } from '@/apis/monitor'
import { getCurrentTenant, pageTenants, type PlatformTenant } from '@/apis/platform'
import { pageUsers } from '@/apis/systemUser'
import { pageTrunks, TRUNK_TYPE_OPTIONS, type CallTrunk } from '@/apis/trunk'
import { pageNumbers } from '@/apis/number'
import { pageDids } from '@/apis/did'
import { pageSkillGroups } from '@/apis/skill'
import { pageRoutes } from '@/apis/route'
import { pageIvrFlows } from '@/apis/ivrFlow'
import { pageOutboundTasks } from '@/apis/outbound'
import { getUser, isTenantScope } from '@/utils/auth'
import { dashboardHero, resetDashboardHero } from '@/composables/useDashboardHero'
import BarMeter from '@/components/BarMeter.vue'
import EmptyState from '@/components/EmptyState.vue'
import { useRouter } from 'vue-router'
import { Check } from '@element-plus/icons-vue'
import { xfTagType } from '@/consts/status'
import DashboardOnboarding from './components/DashboardOnboarding.vue'
import DashboardGlance from './components/DashboardGlance.vue'
import DashboardCallMix from './components/DashboardCallMix.vue'
import DashboardSeatStatus from './components/DashboardSeatStatus.vue'
import DashboardTrend from './components/DashboardTrend.vue'
import DashboardSessionPhases from './components/DashboardSessionPhases.vue'
import DashboardQueues from './components/DashboardQueues.vue'
import DashboardResources from './components/DashboardResources.vue'
import DashboardLines from './components/DashboardLines.vue'
import DashboardRecentCalls from './components/DashboardRecentCalls.vue'
import DashboardTenants from './components/DashboardTenants.vue'

const user = getUser()
const router = useRouter()
const scopedToken = isTenantScope()
const tenantContext = scopedToken || (!!user?.tenantCode && user.tenantCode !== '000000')
/** 坐席数必须标口径范围（全域 / 本租户），和坐席工作台、实时监控对得上 */
const scopeWord = tenantContext ? '本租户' : '全域'
const tenantEntry = tenantContext ? '/system/org' : '/platform/tenant'
const loading = ref(false)
const updatedAt = ref('')
const narrow = ref(window.innerWidth <= 1200)

/** 顶栏欢迎区只同步更新时间；刷新按钮的转圈由 load 自己控制，页面不遮罩 */
watch(
  updatedAt,
  () => {
    dashboardHero.updatedAt = updatedAt.value
  },
  { immediate: true }
)

const warning = ref('')
let inFlight = false
let timer: number | undefined

/** 线路 = 中继，带今日呼叫量 */
type LineRow = CallTrunk & {
  todayTotal: number
  todayAnswered: number
  todayMissed: number
  todayAvg: number
  todayRate: number | null
}

const seatSummary = ref({ total: 0, online: 0, idle: 0, busy: 0, rest: 0, afterCall: 0 })
const calls = ref({
  total: 0,
  answered: 0,
  inbound: 0,
  outbound: 0,
  inner: 0,
  transfer: 0,
  ai: 0,
  answerRate: 0,
  aiRate: 0,
  avgSeconds: 0,
  hourly: [] as CdrHourlyStat[]
})
const live = ref({
  sessions: 0,
  queues: [] as Array<{ skillId: string | number; queueName: string; showName: string; members: number; available: number; paused: number }>
})
const liveSessions = ref<RealtimeSession[]>([])
const tenants = ref<PlatformTenant[]>([])
const tenantTotal = ref(0)
const tenantEnabled = ref(0)
const usersTotal = ref(0)
const lines = ref<LineRow[]>([])
/** 今日没走中继的通话数（后端 line 报表里的「(未走中继)」组），单独提示，免得和线路行对不上 */
const unroutedToday = ref(0)
const onboardingSeats = ref<Seat[]>([])
const routeTotal = ref(0)
const flowTotal = ref(0)
const onboardingReopened = ref(false)
const resources = ref({ trunk: 0, trunkEnabled: 0, number: 0, did: 0, skill: 0, outboundRunning: 0 })
const recentCalls = ref<CdrRecord[]>([])
const aiConfigured = ref<boolean | null>(null)

/** 每个数据源单独记可用性，接口失败时显示「—」而不是假 0 */
const sourceOk = ref({
  calls: false,
  monitor: false,
  seats: false,
  users: false,
  tenants: false,
  trunks: false,
  numbers: false,
  dids: false,
  skills: false,
  routes: false,
  flows: false,
  outbound: false,
  recent: false,
  ai: false
})

/**
 * 刷新途中某个接口失败时不要把已经拿到数据的那一块打回「—」或空态，
 * 只有首屏（updatedAt 还是空）才切失败态；失败原因仍由顶部 warning 说明。
 */
function setSource(key: keyof typeof sourceOk.value, ok: boolean) {
  if (ok) {
    sourceOk.value[key] = true
  } else if (!updatedAt.value) {
    sourceOk.value[key] = false
  }
}

/** 顶部概览条：六个跨域数字，点哪块进哪页 */
const glance = computed(() => {
  const call = calls.value
  const seat = seatSummary.value
  const callOk = sourceOk.value.calls
  const monitorOk = sourceOk.value.monitor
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
      value: monitorOk ? formatCount(live.value.sessions) : '—',
      sub: monitorOk ? `队列 ${live.value.queues.length} 个` : '实时会话未取到',
      to: '/calling/monitor'
    }
  ]
})

/** 今日通话按类型分三根柱，柱高按峰值归一，避免小项被压成一条线 */
const callBars = computed(() => {
  const rows = [
    { key: 'inbound', label: '呼入', value: calls.value.inbound },
    { key: 'outbound', label: '呼出', value: calls.value.outbound },
    { key: 'inner', label: '内部通话', value: calls.value.inner }
  ]
  const peak = Math.max(1, ...rows.map((row) => row.value))
  return rows.map((row) => ({
    ...row,
    height: row.value > 0 ? Math.max(4, Math.round((row.value / peak) * 100)) : 0,
    share: calls.value.total ? formatRate((row.value / calls.value.total) * 100) : '—'
  }))
})

/** AI 独立完成 / 转人工 两条分流，口径写在脚注，不混算 */
const splits = computed(() => {
  const call = calls.value
  return [
    {
      key: 'ai',
      label: 'AI 独立完成',
      value: call.ai,
      max: call.answered,
      rate: formatRate(call.aiRate),
      base: '占已接听',
      tone: 'primary' as const
    },
    {
      key: 'transfer',
      label: '转人工',
      value: call.transfer,
      max: call.inbound,
      rate: call.inbound ? formatRate((call.transfer / call.inbound) * 100) : '—',
      base: '占呼入',
      tone: 'warn' as const
    }
  ]
})

/**
 * 今日 24 小时分布：柱高按当天峰值归一，柱内下半截是已接听、上半截是未接听，
 * 一根柱同时读出「这个小时有多少通、其中接通多少」。没通话的小时柱高 0，刻度照留。
 */
const trend = computed(() => {
  const rows = calls.value.hourly ?? []
  const peak = rows.reduce((max, row) => Math.max(max, row.total), 0)
  const scale = Math.max(1, peak)
  return rows.map((row) => ({
    hour: row.hour,
    total: row.total,
    answered: row.answered,
    answeredHeight: (row.answered / scale) * 100,
    missedHeight: (Math.max(0, row.missed) / scale) * 100
  }))
})

const trendPeak = computed(() => {
  const rows = calls.value.hourly ?? []
  return rows.reduce((best, row) => (row.total > best.total ? { hour: row.hour, total: row.total } : best), {
    hour: 0,
    total: 0
  })
})

/** 坐席五态，横条长度按坐席总数比，标签本身已区分状态，不靠颜色猜 */
const seatRows = computed(() => {
  const seat = seatSummary.value
  const total = seat.total
  return [
    { key: 'idle', label: '空闲', value: seat.idle, tone: 'success' as const },
    { key: 'busy', label: '通话中', value: seat.busy, tone: 'primary' as const },
    { key: 'rest', label: '小休', value: seat.rest, tone: 'warn' as const },
    { key: 'after', label: '话后处理', value: seat.afterCall, tone: 'warn-soft' as const },
    { key: 'offline', label: '离线', value: Math.max(0, total - seat.online), tone: 'muted' as const }
  ].map((row) => ({ ...row, share: total ? formatRate((row.value / total) * 100) : '—' }))
})

const seatTotal = computed(() => seatSummary.value.total)

/** 进行中会话按阶段归并：工作台只给分布，逐条明细留在实时监控页 */
const phaseGroups = computed(() => {
  const groups = [
    { key: 'conversing', label: '对话中', phases: ['CONVERSING'], tone: 'primary' as const },
    { key: 'announcing', label: '转人工播报', phases: ['TRANSFER_ANNOUNCING'], tone: 'warn' as const },
    { key: 'transferring', label: '转人工中', phases: ['TRANSFERRING', 'RESUMING'], tone: 'warn-soft' as const },
    { key: 'closing', label: '收尾挂机', phases: ['CLOSING', 'HANGUP'], tone: 'muted' as const }
  ]
  return groups.map((group) => ({
    ...group,
    value: liveSessions.value.filter((session) => group.phases.includes(String(session.phase ?? ''))).length
  }))
})
const phaseTotal = computed(() => liveSessions.value.length)
const longestSession = computed(() => liveSessions.value.reduce((max, session) => Math.max(max, session.durationSeconds ?? 0), 0))

/** 队列按「可用人最少」排在前面，管理者先看到快扛不住的那个 */
const queueRows = computed(() =>
  live.value.queues
    .toSorted((left, right) => left.available - right.available || right.members - left.members)
    .slice(0, 4)
)
const queueRest = computed(() => Math.max(0, live.value.queues.length - queueRows.value.length))
const queuePaused = computed(() => live.value.queues.reduce((sum, row) => sum + (row.paused ?? 0), 0))

const resourceRows = computed(() => [
  {
    key: 'trunk',
    label: '线路',
    note: '启用 / 总数',
    value: sourceOk.value.trunks ? `${resources.value.trunkEnabled} / ${resources.value.trunk}` : '—',
    to: '/calling/trunk'
  },
  { key: 'number', label: '号码', note: '号码池', value: sourceOk.value.numbers ? formatCount(resources.value.number) : '—', to: '/calling/number' },
  { key: 'did', label: 'DID', note: '外线直拨', value: sourceOk.value.dids ? formatCount(resources.value.did) : '—', to: '/calling/did' },
  { key: 'skill', label: '技能组', note: '队列', value: sourceOk.value.skills ? formatCount(resources.value.skill) : '—', to: '/calling/skill' },
  {
    key: 'outbound',
    label: '外呼任务',
    note: '进行中',
    value: sourceOk.value.outbound ? formatCount(resources.value.outboundRunning) : '—',
    to: '/calling/outbound'
  },
  {
    key: 'tenant',
    label: '租户',
    note: '启用 / 总数',
    value: sourceOk.value.tenants ? `${tenantEnabled.value} / ${tenantTotal.value}` : '—',
    to: tenantEntry
  },
  { key: 'user', label: '后台用户', note: '账号', value: sourceOk.value.users ? formatCount(usersTotal.value) : '—', to: '/system/user' }
])

/** 六步开通清单：全部用现有接口的 total/enabled，不新增后端字段 */
const onboardingSteps = computed(() => {
  const hasSeat = (seatSummary.value.total || onboardingSeats.value.length) > 0
  const boundSeat = onboardingSeats.value.some((seat) => !!seat.extension && seat.enabled !== false)
  const hasNumber = resources.value.number + resources.value.did > 0
  const hasRoute = routeTotal.value > 0 || flowTotal.value > 0
  const hasLine = resources.value.trunkEnabled > 0
  return [
    {
      key: 'trunk',
      label: '线路',
      done: hasLine,
      started: resources.value.trunk > 0,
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
      done: resources.value.skill > 0,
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
      done: calls.value.answered > 0,
      started: calls.value.total > 0,
      why: '打通一通，才知道整条链路真的通',
      to: '/calling/cdr',
      action: '看记录'
    }
  ]
})

const onboardingDoneCount = computed(() => onboardingSteps.value.filter((step) => step.done).length)
const onboardingDone = computed(() => onboardingDoneCount.value === onboardingSteps.value.length)
const currentOnboardingStep = computed(() => onboardingSteps.value.find((step) => !step.done) ?? onboardingSteps.value[onboardingSteps.value.length - 1])

/** 数据没取全时不判断开通状态，避免把接口失败误报成「没配置」 */
const onboardingReady = computed(
  () =>
    sourceOk.value.trunks &&
    (sourceOk.value.numbers || sourceOk.value.dids) &&
    sourceOk.value.skills &&
    sourceOk.value.seats &&
    (sourceOk.value.routes || sourceOk.value.flows) &&
    sourceOk.value.calls
)

const showOnboarding = computed(
  () => onboardingReady.value && (!onboardingDone.value || onboardingReopened.value)
)

watch(
  onboardingDone,
  (done) => {
    dashboardHero.onboardingDone = done
    if (done) onboardingReopened.value = false
  },
  { immediate: true }
)




function formatCount(value?: number | null) {
  if (value === null || value === undefined || Number.isNaN(value)) return '—'
  return Number(value).toLocaleString('zh-CN')
}

function formatRate(value?: number | null) {
  if (value === null || value === undefined || Number.isNaN(value)) return '—'
  return `${Number(value).toFixed(1)}%`
}

function formatDuration(seconds?: number) {
  if (!seconds || seconds < 0) return '00:00'
  const minute = Math.floor(seconds / 60)
  const second = Math.floor(seconds % 60)
  return `${String(minute).padStart(2, '0')}:${String(second).padStart(2, '0')}`
}

function trunkTypeLabel(value?: number) {
  return TRUNK_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? '双向'
}

function callTypeLabel(value?: number) {
  return CALL_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? '—'
}

/**
 * 与话单页同一口径：先看通话状态，state < 10 一律没挂断（3 是保持）。
 * 之前先判 hangupTime 会把「卡在保持」的异常话单显示成「已挂断」，和话单页对不上。
 */
function callResultLabel(record: CdrRecord) {
  const state = record.state ?? 0
  if (state < 10) return state === 3 ? '保持中' : '通话中'
  return HANGUP_STATE_OPTIONS.find((item) => item.value === record.hangupState)?.label ?? '已挂断'
}

/** CallInfoDO 的时间字段是 Date，后端按毫秒时间戳返回；数字字符串也要先还原再解析 */
function parseCallTime(value?: string | number | null) {
  if (value === undefined || value === null || value === '') return null
  const raw = typeof value === 'string' && /^\d{10,13}$/.test(value) ? Number(value) : value
  const parsed = dayjs(raw)
  return parsed.isValid() ? parsed : null
}

function callTimeLabel(value?: string | number) {
  const parsed = parseCallTime(value)
  return parsed ? parsed.format('HH:mm:ss') : '—'
}

function callDuration(record: CdrRecord) {
  const answered = parseCallTime(record.answerTime)
  const hangup = parseCallTime(record.hangupTime)
  if (!answered || !hangup) return '—'
  const seconds = hangup.diff(answered, 'second')
  return seconds >= 0 ? formatDuration(seconds) : '—'
}

async function load() {
  if (inFlight) return
  inFlight = true
  // 只有首屏（还没有任何数据）才给整页遮罩；轮询与手动刷新都是静默替换
  loading.value = !updatedAt.value
  dashboardHero.loading = true
  const start = dayjs().startOf('day').format('YYYY-MM-DD HH:mm:ss')
  const end = dayjs().endOf('day').format('YYYY-MM-DD HH:mm:ss')
  const failed: string[] = []

  const [
    cdrRes,
    monitorRes,
    seatRes,
    userRes,
    tenantRes,
    trunkRes,
    lineReportRes,
    numberRes,
    didRes,
    skillRes,
    routeRes,
    flowRes,
    outboundRes,
    recentRes,
    aiRes
  ] = await Promise.allSettled([
    getCdrStats(dayjs().format('YYYY-MM-DD')),
    fetchRealtimeMonitor(),
    pageSeats({ pageNum: 1, pageSize: 200 }),
    pageUsers({ pageNum: 1, pageSize: 1 }),
    tenantContext ? getCurrentTenant() : pageTenants({ pageNum: 1, pageSize: 200 }),
    pageTrunks({ pageNum: 1, pageSize: 200 }),
    reportCdr('line', { beginTime: start, endTime: end }),
    pageNumbers({ pageNum: 1, pageSize: 1 }),
    pageDids({ pageNum: 1, pageSize: 1 }),
    pageSkillGroups({ pageNum: 1, pageSize: 1 }),
    pageRoutes({ pageNum: 1, pageSize: 1 }),
    pageIvrFlows({ pageNum: 1, pageSize: 1 }),
    pageOutboundTasks({ status: 1, pageNum: 1, pageSize: 1 }),
    pageCdrRecords({ pageNum: 1, pageSize: 6, beginTime: start, endTime: end }),
    getAiStatus()
  ])

  if (cdrRes.status === 'fulfilled') {
    setSource('calls', true)
    const data = cdrRes.value.data
    calls.value = {
      total: data?.totalCalls ?? 0,
      answered: data?.answeredCalls ?? 0,
      inbound: data?.inboundCalls ?? 0,
      outbound: data?.outboundCalls ?? 0,
      inner: data?.innerCalls ?? 0,
      transfer: data?.transferCalls ?? 0,
      ai: data?.aiCalls ?? 0,
      answerRate: data?.answerRate ?? 0,
      aiRate: data?.aiRate ?? 0,
      avgSeconds: data?.avgDurationSeconds ?? 0,
      hourly: data?.hourly ?? []
    }
  } else {
    setSource('calls', false)
    failed.push('今日通话')
  }

  if (monitorRes.status === 'fulfilled') {
    setSource('monitor', true)
    const data = monitorRes.value.data
    seatSummary.value = {
      total: data?.summary?.total ?? seatSummary.value.total,
      online: data?.summary?.online ?? 0,
      idle: data?.summary?.idle ?? 0,
      busy: data?.summary?.busy ?? 0,
      rest: data?.summary?.rest ?? 0,
      afterCall: data?.summary?.afterCall ?? 0
    }
    live.value = {
      sessions: data?.sessionCount ?? (data?.sessions?.length ?? 0),
      queues: (data?.queues ?? []).map((queue) => ({
        skillId: queue.skillId,
        queueName: queue.queueName,
        showName: queue.showName,
        members: queue.members,
        available: queue.available,
        paused: queue.paused
      }))
    }
    liveSessions.value = data?.sessions ?? []
  } else {
    setSource('monitor', false)
    failed.push('实时坐席')
    if (seatRes.status === 'fulfilled') {
      seatSummary.value.total = seatRes.value.data?.total ?? 0
    }
  }
  setSource('seats', seatRes.status === 'fulfilled')
  if (seatRes.status === 'fulfilled') {
    onboardingSeats.value = seatRes.value.data?.list ?? []
  }

  if (userRes.status === 'fulfilled') {
    setSource('users', true)
    usersTotal.value = userRes.value.data?.total ?? 0
  } else {
    setSource('users', false)
    failed.push('用户')
  }

  if (tenantRes.status === 'fulfilled') {
    setSource('tenants', true)
    const data = tenantRes.value.data
    if (tenantContext) {
      // 作用域令牌只能看当前租户，平台租户列表接口会直接 401
      const current = data as unknown as PlatformTenant
      tenants.value = current?.tenantCode ? [current] : []
      tenantTotal.value = tenants.value.length
    } else {
      const page = data as unknown as { list?: PlatformTenant[]; total?: number }
      tenants.value = page?.list ?? []
      tenantTotal.value = page?.total ?? tenants.value.length
    }
    tenantEnabled.value = tenants.value.filter((item) => item.enabled === true || item.enabled === 1).length
  } else {
    // 租户身份看不到平台视角，不当作故障；已有数据就留着，别刷成空表
    setSource('tenants', false)
    if (!tenantTotal.value) {
      tenants.value = []
    }
  }

  const lineStats = new Map<string, CdrDimensionStat>()
  if (lineReportRes.status === 'fulfilled') {
    for (const row of lineReportRes.value.data ?? []) {
      lineStats.set(row.key, row)
    }
    // 后端把没有 channel_line 的通话单列成「(未走中继)」一组，不在任何线路行里出现，
    // 不单独说出来就会出现「今日通话 2 / 线路今日呼叫 0」这种让人以为丢了数据的组合
    unroutedToday.value = lineStats.get('(未走中继)')?.total ?? 0
  } else {
    failed.push('线路报表')
  }

  if (trunkRes.status === 'fulfilled') {
    setSource('trunks', true)
    const list = trunkRes.value.data?.list ?? []
    lines.value = list.map((trunk) => {
      const stat = lineStats.get(trunk.name) || lineStats.get(trunk.lineNumber || '')
      return {
        ...trunk,
        todayTotal: stat?.total ?? 0,
        todayAnswered: stat?.answered ?? 0,
        todayMissed: stat?.missed ?? 0,
        todayAvg: stat?.avgSeconds ?? 0,
        todayRate: stat ? stat.answerRate : null
      }
    })
    resources.value.trunk = trunkRes.value.data?.total ?? list.length
    resources.value.trunkEnabled = list.filter((item) => item.enabled).length
  } else {
    setSource('trunks', false)
    failed.push('线路')
  }

  setSource('numbers', numberRes.status === 'fulfilled')
  setSource('dids', didRes.status === 'fulfilled')
  setSource('skills', skillRes.status === 'fulfilled')
  setSource('routes', routeRes.status === 'fulfilled')
  setSource('flows', flowRes.status === 'fulfilled')
  routeTotal.value = routeRes.status === 'fulfilled' ? routeRes.value.data?.total ?? 0 : 0
  flowTotal.value = flowRes.status === 'fulfilled' ? flowRes.value.data?.total ?? 0 : 0
  setSource('outbound', outboundRes.status === 'fulfilled')
  resources.value.number = numberRes.status === 'fulfilled' ? numberRes.value.data?.total ?? 0 : 0
  resources.value.did = didRes.status === 'fulfilled' ? didRes.value.data?.total ?? 0 : 0
  resources.value.skill = skillRes.status === 'fulfilled' ? skillRes.value.data?.total ?? 0 : 0
  resources.value.outboundRunning = outboundRes.status === 'fulfilled' ? outboundRes.value.data?.total ?? 0 : 0

  if (recentRes.status === 'fulfilled') {
    setSource('recent', true)
    recentCalls.value = recentRes.value.data?.list ?? []
  } else {
    setSource('recent', false)
    failed.push('最近通话')
  }

  if (aiRes.status === 'fulfilled') {
    setSource('ai', true)
    aiConfigured.value = aiRes.value.data?.configured ?? null
  } else {
    setSource('ai', false)
    if (updatedAt.value === '') aiConfigured.value = null
    failed.push('AI 状态')
  }

  warning.value = failed.length ? `部分数据未取到：${failed.join('、')}（其余照常）` : ''
  updatedAt.value = dayjs().format('HH:mm:ss')
  loading.value = false
  dashboardHero.loading = false
  inFlight = false
}

function scheduleRefresh() {
  window.clearInterval(timer)
  timer = window.setInterval(() => {
    if (document.visibilityState === 'visible') load()
  }, 15000)
}

function syncNarrow() {
  narrow.value = window.innerWidth <= 1200
}

onMounted(() => {
  dashboardHero.onRefresh = load
  dashboardHero.onShowOnboarding = () => {
    onboardingReopened.value = true
  }
  load()
  scheduleRefresh()
  window.addEventListener('resize', syncNarrow)
})

onBeforeUnmount(() => {
  window.clearInterval(timer)
  window.removeEventListener('resize', syncNarrow)
  resetDashboardHero()
})
</script>
<template>
  <div class="xf-page">
    <div class="xf-spin-box"  v-loading="loading">
      <div class="board">
        <!-- 开通清单：未完成固定首屏一行；六步全绿后自动淡出，可从顶栏「开通进度」回看 -->
        <DashboardOnboarding
          :visible="showOnboarding"
          :steps="onboardingSteps"
          :done-count="onboardingDoneCount"
          :total="onboardingSteps.length"
          :current-key="currentOnboardingStep?.key"
          :current-why="currentOnboardingStep?.why"
          :current-action="currentOnboardingStep?.action"
          :done="onboardingDone"
          @collapse="onboardingReopened = false"
          @go="router.push(currentOnboardingStep.to)"
        />

        <!-- 概览条：六个数字一行读完，点哪块进哪页 -->
        <DashboardGlance :items="glance" :scope-word="scopeWord" />

        <p v-if="warning" class="note note--warn">{{ warning }}</p>
        <p v-if="aiConfigured === false" class="note">
          AI 模型未配置，AI 通话与完成率会保持 0
          <RouterLink to="/ivr/model" class="note__link">去配置</RouterLink>
        </p>

        <!-- 第一屏：今天怎么样 + 现在忙不忙 -->
        <div class="row-charts">
          <DashboardCallMix
            :calls="calls"
            :calls-ok="sourceOk.calls"
            :bars="callBars"
            :splits="splits"
            :format-count="formatCount"
          />
          <DashboardSeatStatus
            :rows="seatRows"
            :total="seatTotal"
            :online="seatSummary.online"
            :monitor-ok="sourceOk.monitor"
            :scope-word="scopeWord"
          />
        </div>

        <!-- 今日 24 小时分布：整宽，柱内分已接听/未接听两段 -->
        <div class="row-trend">
          <DashboardTrend
            :rows="trend"
            :peak="trendPeak"
            :calls-total="calls.total"
            :calls-answered="calls.answered"
            :calls-ok="sourceOk.calls"
            :format-count="formatCount"
          />
        </div>

        <!-- 第二屏：正在发生的事 + 资源水位，三块同一行、同一高度 -->
        <div class="row-live">
          <DashboardSessionPhases
            :groups="phaseGroups"
            :total="phaseTotal"
            :longest="longestSession"
            :monitor-ok="sourceOk.monitor"
            :format-duration="formatDuration"
          />
          <DashboardQueues
            :rows="queueRows"
            :queue-count="live.queues.length"
            :paused="queuePaused"
            :rest="queueRest"
            :monitor-ok="sourceOk.monitor"
          />
          <DashboardResources :rows="resourceRows" />
        </div>

        <!-- 第三屏：线路明细 -->
        <DashboardLines
          :rows="lines"
          :narrow="narrow"
          :trunks-ok="sourceOk.trunks"
          :trunk-enabled="resources.trunkEnabled"
          :trunk-total="resources.trunk"
          :unrouted="unroutedToday"
          :format-rate="formatRate"
          :format-duration="formatDuration"
          :trunk-type-label="trunkTypeLabel"
          :xf-tag-type="xfTagType"
        />

        <!-- 第四屏：最近通话 -->
        <DashboardRecentCalls
          :rows="recentCalls"
          :recent-ok="sourceOk.recent"
          :call-time-label="callTimeLabel"
          :call-type-label="callTypeLabel"
          :call-result-label="callResultLabel"
          :call-duration="callDuration"
        />

        <!-- 第五屏：租户用量（平台视角） -->
        <DashboardTenants
          v-if="tenants.length"
          :rows="tenants"
          :narrow="narrow"
          :tenant-total="tenantTotal"
          :tenant-enabled="tenantEnabled"
          :xf-tag-type="xfTagType"
        />
      </div>
    </div>
  </div>
</template>

<style scoped lang="less">
/* 页面统一紧凑口径：卡片内边距 16，区块间距 12，卡片内标题到内容 12 */
.xf-page .xf-card {
  padding: var(--xf-gap-md);
}

.board {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap);
  min-width: 0;
}

/* ---------- 说明行 ---------- */
.note {
  margin: 0;
  font-size: var(--xf-font-xs);
  line-height: 18px;
  color: var(--xf-text-3);
}

.note--warn {
  color: var(--xf-warn);
}

.note__link {
  color: var(--xf-primary);
  text-decoration: none;
}

.note__link:hover {
  color: var(--xf-primary-hover);
}

/* ---------- 区块布局：容器留在页面，子组件只填内部 ---------- */
.row-charts {
  display: grid;
  grid-template-columns: minmax(0, 1.5fr) minmax(0, 1fr);
  align-items: stretch;
  gap: var(--xf-gap);
  min-width: 0;
}

.row-trend {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  min-width: 0;
}

.row-live {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  align-items: stretch;
  gap: var(--xf-gap);
  min-width: 0;
}

@media (max-width: 1100px) {
  .row-charts {
    grid-template-columns: minmax(0, 1fr);
  }

  .row-live {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
