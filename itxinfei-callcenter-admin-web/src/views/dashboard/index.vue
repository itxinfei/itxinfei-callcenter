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
        <Transition name="onboarding-fade">
          <section v-if="showOnboarding" class="xf-card onboarding">
            <div class="onboarding__lead">
              <span class="onboarding__title">开通进度 <b>{{ onboardingDoneCount }}/{{ onboardingSteps.length }}</b></span>
              <span class="onboarding__why">{{ currentOnboardingStep?.why }}</span>
            </div>
            <div class="onboarding__steps">
              <el-tooltip v-for="(step, index) in onboardingSteps" :key="step.key" content="step.why">
                <RouterLink
                  :to="step.to"
 class="onboarding__step"
                  :class="{
                    'is-done': step.done,
                    'is-current': step.key === currentOnboardingStep?.key && !step.done,
                    'is-started': step.started && !step.done
                  }"
                >
                  <span class="onboarding__dot">
                    <Check v-if="step.done" />
                    <template v-else>{{ index + 1 }}</template>
                  </span>
                  <span class="onboarding__label">{{ step.label }}</span>
                </RouterLink>
              </el-tooltip>
            </div>
            <el-button
 v-if="!onboardingDone"
 type="primary"
 size="small"
              @click="router.push(currentOnboardingStep.to)"
            >
              {{ currentOnboardingStep.action }}
            </el-button>
            <el-button v-else type="text" size="small" @click="onboardingReopened = false">收起</el-button>
          </section>
        </Transition>

        <!-- 概览条：六个数字一行读完，点哪块进哪页 -->
        <section class="xf-card glance">
          <RouterLink v-for="item in glance" :key="item.key" :to="item.to" class="glance__cell">
            <span class="glance__label">
              {{ item.label }}
              <em v-if="item.key === 'seat'" class="glance__scope">· {{ scopeWord }}</em>
            </span>
            <span class="glance__value">{{ item.value }}</span>
            <span class="glance__sub">{{ item.sub }}</span>
          </RouterLink>
        </section>

        <p v-if="warning" class="note note--warn">{{ warning }}</p>
        <p v-if="aiConfigured === false" class="note">
 AI 模型未配置，AI 通话与完成率会保持 0
          <RouterLink to="/ivr/model" class="note__link">去配置</RouterLink>
        </p>

        <!-- 第一屏：今天怎么样 + 现在忙不忙 -->
        <div class="row-charts">
          <section class="xf-card tile chart">
            <div class="card__head">
              <h3 class="card__title">今日通话构成</h3>
              <span class="card__meta">单位：通 · 共 {{ sourceOk.calls ? formatCount(calls.total) : '—' }}</span>
            </div>

            <div v-if="sourceOk.calls && calls.total" class="chart__body">
              <div
 class="plot"
 role="img"
                :aria-label="`今日通话构成：呼入 ${calls.inbound} 通，呼出 ${calls.outbound} 通，内部通话 ${calls.inner} 通`"
              >
                <div v-for="bar in callBars" :key="bar.key" class="bar">
                  <span class="bar__value">{{ formatCount(bar.value) }}</span>
                  <div class="bar__well">
                    <div class="bar__fill" :style="{ height: `${bar.height}%` }" />
                  </div>
                  <span class="bar__label">
                    {{ bar.label }}
                    <em class="bar__share">{{ bar.share }}</em>
                  </span>
                </div>
              </div>

              <div class="splits">
                <div v-for="item in splits" :key="item.key" class="split">
                  <div class="split__top">
                    <span class="split__label">{{ item.label }}</span>
                    <span class="split__value">{{ formatCount(item.value) }}</span>
                  </div>
                  <BarMeter :value="item.value" :max="item.max" :tone="item.tone" />
                  <div class="split__foot">
                    <span>{{ item.base }}</span>
                    <span>{{ item.rate }}</span>
                  </div>
                </div>
              </div>
            </div>
            <EmptyState v-else class="tile__empty" compact :description="sourceOk.calls ? '今天还没有通话' : '通话数据暂时取不到，稍后自动重试'" />
          </section>

          <section class="xf-card tile">
            <div class="card__head">
              <h3 class="card__title">坐席状态</h3>
              <span class="card__meta">
                {{ sourceOk.monitor ? `${scopeWord} · 在线 ${seatSummary.online} / ${seatSummary.total}` : '实时状态未取到' }}
              </span>
            </div>

            <div v-if="sourceOk.monitor" class="seats">
              <div v-for="row in seatRows" :key="row.key" class="seat">
                <span class="seat__label">{{ row.label }}</span>
                <BarMeter :value="row.value" :max="seatTotal" :tone="row.tone" />
                <span class="seat__value">
                  {{ row.value }}
                  <em>{{ row.share }}</em>
                </span>
              </div>
            </div>
            <EmptyState v-else class="tile__empty" compact description="实时坐席状态暂时取不到，稍后自动重试" />
          </section>
        </div>

        <!-- 今日 24 小时分布：整宽，柱内分已接听/未接听两段 -->
        <div class="row-trend">
          <section class="xf-card tile trend">
            <div class="card__head">
              <h3 class="card__title">今日 24 小时通话分布</h3>
              <span class="card__meta">
                {{ sourceOk.calls && calls.total ? `单位：通 · 峰值 ${trendPeak.hour}:00 共 ${formatCount(trendPeak.total)} 通` : '单位：通' }}
              </span>
            </div>

            <div v-if="sourceOk.calls && calls.total" class="trend__body">
              <div
 class="trend__plot"
 role="img"
                :aria-label="`今日 24 小时通话分布，合计 ${calls.total} 通、接通 ${calls.answered} 通，峰值在 ${trendPeak.hour} 点`"
              >
                <div v-for="row in trend" :key="row.hour" class="hbar">
                  <span class="hbar__value">{{ row.total ? formatCount(row.total) : '' }}</span>
                  <div class="hbar__well">
                    <div class="hbar__column" :title="`${row.hour}:00 共 ${row.total} 通，接通 ${row.answered} 通`">
                      <div class="hbar__missed" :style="{ height: `${row.missedHeight}%` }" />
                      <div class="hbar__answered" :style="{ height: `${row.answeredHeight}%` }" />
                    </div>
                  </div>
                  <span class="hbar__tick" :class="{ 'hbar__tick--on': row.hour % 3 === 0 }">
                    {{ row.hour % 3 === 0 ? `${row.hour}` : '' }}
                  </span>
                </div>
              </div>

              <div class="trend__legend">
                <span class="legend"><i class="legend__chip legend__chip--answered" />已接听</span>
                <span class="legend"><i class="legend__chip legend__chip--missed" />未接听</span>
                <span class="legend legend--hint">柱高按峰值归一</span>
              </div>
            </div>
            <EmptyState v-else class="tile__empty" compact :description="sourceOk.calls ? '今天还没有通话' : '通话数据暂时取不到，稍后自动重试'" />
          </section>
        </div>

        <!-- 第二屏：正在发生的事 + 资源水位，三块同一行、同一高度 -->
        <div class="row-live">
          <section class="xf-card tile">
            <div class="card__head">
              <h3 class="card__title">会话阶段</h3>
              <RouterLink to="/calling/monitor" class="card__link">实时监控</RouterLink>
            </div>
            <p v-if="phaseTotal" class="tile__sub">
              当前 {{ phaseTotal }} 通 AI 会话在进行 · 最长已持续 {{ formatDuration(longestSession) }}
            </p>
            <div v-if="sourceOk.monitor && phaseTotal" class="phases">
              <div v-for="row in phaseGroups" :key="row.key" class="phase">
                <div class="phase__top">
                  <span class="phase__label">{{ row.label }}</span>
                  <span class="phase__value">{{ row.value }}</span>
                </div>
                <BarMeter :value="row.value" :max="phaseTotal" :tone="row.tone" />
              </div>
            </div>
            <p v-else class="card__empty">
              {{ sourceOk.monitor ? '当前没有进行中的 AI 会话' : '实时会话暂时取不到，稍后自动重试' }}
            </p>
          </section>

          <section class="xf-card tile">
            <div class="card__head">
              <h3 class="card__title">队列负载</h3>
              <RouterLink to="/calling/skill" class="card__link">技能组</RouterLink>
            </div>
            <p class="tile__sub">
              {{ sourceOk.monitor ? `${live.queues.length} 个队列 · 暂停 ${queuePaused} 人` : '实时数据未取到' }}
            </p>
            <div v-if="sourceOk.monitor && queueRows.length" class="queues">
              <div v-for="row in queueRows" :key="row.skillId" class="queue">
                <div class="queue__top">
                  <span class="queue__name">{{ row.showName || row.queueName }}</span>
                  <span class="queue__meta" :class="{ 'is-starved': row.members > 0 && row.available === 0 }">
                    可用 {{ row.available }} / {{ row.members }}
                  </span>
                </div>
                <BarMeter :value="row.available" :max="row.members" :tone="row.available > 0 ? 'primary' : 'warn'" />
              </div>
            </div>
            <p v-else class="card__empty">{{ sourceOk.monitor ? '还没有配置技能组队列' : '队列数据暂时取不到，稍后自动重试' }}</p>
            <RouterLink v-if="queueRest" to="/calling/skill" class="tile__foot">另 {{ queueRest }} 个队列</RouterLink>
          </section>

          <section class="xf-card tile">
            <div class="card__head">
              <h3 class="card__title">资源配置</h3>
              <RouterLink to="/calling/trunk" class="card__link">线路配置</RouterLink>
            </div>
            <div class="resources">
              <RouterLink v-for="row in resourceRows" :key="row.key" :to="row.to" class="resource">
                <span class="resource__name">
                  {{ row.label }}
                  <em class="resource__note">{{ row.note }}</em>
                </span>
                <span class="resource__value">{{ row.value }}</span>
              </RouterLink>
            </div>
          </section>
        </div>

        <!-- 第三屏：线路明细 -->
        <section class="xf-card tile">
          <div class="card__head">
            <h3 class="card__title">线路运行</h3>
            <RouterLink to="/calling/trunk" class="card__link">全部线路</RouterLink>
          </div>
          <p class="tile__sub">
            {{ sourceOk.trunks ? `启用 ${resources.trunkEnabled} / 共 ${resources.trunk} 条 · 今日呼叫只算落在本线路的通话${unroutedToday ? `，另有 ${unroutedToday} 通未走中继` : ''} · 每 15 秒自动刷新` : '线路数据未取到' }}
          </p>
          <el-table :data="lines" row-key="id" size="small" :max-height="lines.length > 7 ? 280 : undefined">
<el-table-column v-if="narrow" prop="name" label="线路" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="narrow" label="今日呼叫" width="76">
        <template #default="{ row }">
        {{ row.todayTotal }}
        </template>
        </el-table-column>
        <el-table-column v-if="narrow" label="接通率" width="72">
        <template #default="{ row }">
        {{ formatRate(row.todayRate) }}
        </template>
        </el-table-column>
        <el-table-column v-if="narrow" label="状态" width="64">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.enabled ? 'green' : 'default')">{{ row.enabled ? '启用' : '停用' }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(narrow)" prop="name" label="线路" width="190" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(narrow)" label="类型" width="80">
        <template #default="{ row }">
        {{ trunkTypeLabel(row.trunkType) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(narrow)" label="今日呼叫" width="90" align="right">
        <template #default="{ row }">
        {{ row.todayTotal }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(narrow)" label="接通" width="80" align="right">
        <template #default="{ row }">
        {{ row.todayAnswered }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(narrow)" label="未接" width="80" align="right">
        <template #default="{ row }">
        {{ row.todayMissed }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(narrow)" label="均长" width="84" align="right">
        <template #default="{ row }">
        {{ row.todayAvg ? formatDuration(row.todayAvg) : '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(narrow)" label="接通率" width="90" align="right">
        <template #default="{ row }">
        {{ formatRate(row.todayRate) }}
        </template>
        </el-table-column>
        <el-table-column v-else label="状态" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.enabled ? 'green' : 'default')">{{ row.enabled ? '启用' : '停用' }}</el-tag>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState compact :description="sourceOk.trunks ? '还没有配置线路' : '线路数据暂时取不到，稍后自动重试'" />
        </template>
      </el-table>
        </section>

        <!-- 第四屏：最近通话 -->
        <section class="xf-card tile">
          <div class="card__head">
            <h3 class="card__title">最近通话</h3>
            <RouterLink to="/calling/cdr" class="card__link">查看全部</RouterLink>
          </div>
          <div v-if="recentCalls.length" class="recent">
            <div class="recent__head">
              <span>时间</span>
              <span>类型</span>
              <span>号码</span>
              <span class="recent__ext">分机</span>
              <span>结果</span>
              <span class="recent__duration">时长</span>
            </div>
            <div v-for="call in recentCalls" :key="call.id" class="recent__row">
              <span class="recent__time">{{ callTimeLabel(call.callTime) }}</span>
              <span class="recent__type">{{ callTypeLabel(call.type) }}</span>
              <span class="recent__phone">{{ call.phone || '—' }}</span>
              <span class="recent__ext">{{ call.extension || '—' }}</span>
              <span class="recent__result">{{ callResultLabel(call) }}</span>
              <span class="recent__duration">{{ callDuration(call) }}</span>
            </div>
          </div>
          <p v-else class="card__empty">
            {{ sourceOk.recent ? '今天还没有通话记录' : '最近通话暂时取不到，稍后自动重试' }}
          </p>
        </section>

        <!-- 第五屏：租户用量（平台视角） -->
        <section v-if="tenants.length" class="xf-card tile">
          <div class="card__head">
            <h3 class="card__title">租户用量</h3>
            <span class="card__meta">共 {{ tenantTotal }} 个租户 · 启用 {{ tenantEnabled }} 个</span>
          </div>
          <el-table :data="tenants" row-key="tenantCode" size="small" max-height="240">
<el-table-column v-if="narrow" prop="tenantName" label="租户" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="narrow" label="状态" width="64">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.enabled ? 'green' : 'default')">{{ row.enabled ? '启用' : '停用' }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="narrow" label="坐席" width="64">
        <template #default="{ row, column }">
        {{ row[column.key] ?? '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="narrow" label="线路" width="64">
        <template #default="{ row, column }">
        {{ row[column.key] ?? '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(narrow)" prop="tenantName" label="租户" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(narrow)" prop="tenantCode" label="编码" width="110">
        </el-table-column>
        <el-table-column v-if="!(narrow)" label="状态" width="88">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.enabled ? 'green' : 'default')">{{ row.enabled ? '启用' : '停用' }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(narrow)" label="坐席" width="80" align="right">
        <template #default="{ row, column }">
        {{ row[column.key] ?? '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(narrow)" label="线路" width="80" align="right">
        <template #default="{ row, column }">
        {{ row[column.key] ?? '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(narrow)" label="DID" width="80" align="right">
        <template #default="{ row, column }">
        {{ row[column.key] ?? '—' }}
        </template>
        </el-table-column>
        <el-table-column v-else label="账号额度" width="100" align="right">
        <template #default="{ row }">
        {{ row.accountNumber === -1 ? '不限' : row.accountNumber ?? '—' }}
        </template>
        </el-table-column>
      </el-table>
        </section>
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

/* ---------- 开通清单 ---------- */
.onboarding-fade-enter-active,
.onboarding-fade-leave-active {
  transition: opacity 0.2s ease, transform 0.2s ease;
}

.onboarding-fade-enter-from,
.onboarding-fade-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

.xf-page .onboarding {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
  min-height: 56px;
  padding: 0 var(--xf-gap-md);
  overflow: hidden;
}

.onboarding__lead {
  display: flex;
  flex: none;
  flex-direction: column;
  justify-content: center;
  gap: var(--xf-gap-hair);
  width: 208px;
  min-width: 0;
}

.onboarding__title {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-1);
  white-space: nowrap;
}

.onboarding__title b {
  margin-left: var(--xf-gap-2xs);
  font-weight: 600;
  color: var(--xf-primary);
  font-variant-numeric: tabular-nums;
}

.onboarding__why {
  min-width: 0;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.onboarding__steps {
  display: flex;
  flex: 1 1 0;
  gap: var(--xf-gap-xs);
  min-width: 0;
  padding: var(--xf-gap-xs) 0;
  overflow-x: auto;
  scrollbar-width: none;
}

.onboarding__steps::-webkit-scrollbar {
  display: none;
}

.onboarding__step {
  display: flex;
  flex: none;
  align-items: center;
  gap: var(--xf-gap-xs);
  height: 32px;
  padding: 0 var(--xf-gap-xs);
  color: var(--xf-text-2);
  text-decoration: none;
  border: 1px solid transparent;
  border-radius: var(--xf-radius-sm);
  transition: background-color 0.15s ease, border-color 0.15s ease;
}

.onboarding__step:hover {
  background: var(--xf-bg);
  border-color: var(--xf-border);
}

.onboarding__step.is-current {
  background: var(--xf-primary-tint);
  border-color: var(--xf-primary);
  color: var(--xf-primary);
}

.onboarding__step.is-done {
  color: var(--xf-success);
}

.onboarding__dot {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  background: var(--xf-bg);
  border-radius: 50%;
  font-variant-numeric: tabular-nums;
}

.onboarding__step.is-current .onboarding__dot {
  color: var(--xf-primary);
  background: var(--xf-bg);
}

/* 有数据但没配完：琥珀点表示「进行中」，和蓝色当前步边框区分 */
.onboarding__step.is-started .onboarding__dot {
  color: var(--xf-warn);
  background: var(--xf-warn-tint);
}

.onboarding__step.is-done .onboarding__dot {
  color: var(--xf-success);
  background: var(--xf-success-tint);
}

.onboarding__label {
  font-size: var(--xf-font-xs);
  white-space: nowrap;
}

/* ---------- 概览条 ---------- */
.xf-page .glance {
  padding: 0;
  overflow: hidden;
}

.glance {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  min-width: 0;
}

.glance__cell {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-hair);
  min-width: 0;
  padding: var(--xf-gap) var(--xf-gap-md);
  color: inherit;
  text-decoration: none;
  transition: background-color 0.15s ease;
}

.glance__cell:hover {
  background: var(--xf-primary-tint);
}

/* 1px 竖线用伪元素画，不占内容盒宽度，六格数值才能真正对齐 */
.glance__cell::after {
  content: '';
  position: absolute;
  top: 0;
  right: 0;
  width: 1px;
  height: 100%;
  background: var(--xf-border);
}

.glance__cell:last-child::after {
  display: none;
}

.glance__label {
  font-size: var(--xf-font-xs);
  line-height: 16px;
  color: var(--xf-text-3);
}

.glance__scope {
  font-style: normal;
  color: var(--xf-text-3);
}

.glance__value {
  font-size: var(--xf-font-xl);
  line-height: 30px;
  font-weight: 600;
  color: var(--xf-text-1);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.glance__sub {
  font-size: var(--xf-font-xs);
  line-height: 16px;
  color: var(--xf-text-2);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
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

/* ---------- 卡片骨架 ---------- */
.tile {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--xf-gap);
  min-width: 0;
}

.card__title {
  font-size: var(--xf-font-md);
  color: var(--xf-text-1);
}

.card__meta {
  min-width: 0;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.card__link {
  flex: none;
  font-size: var(--xf-font-xs);
  color: var(--xf-primary);
  text-decoration: none;
}

.card__link:hover {
  color: var(--xf-primary-hover);
}

.card__empty {
  margin: auto 0;
  text-align: center;
  font-size: var(--xf-font-sm);
  color: var(--xf-text-3);
}

.tile__sub {
  margin: var(--xf-gap-xs) 0 0;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.tile__foot {
  margin-top: auto;
  padding-top: var(--xf-gap);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  text-decoration: none;
}

.tile__foot:hover {
  color: var(--xf-primary);
}

.tile__empty {
  margin: auto 0;
}

/* ---------- 第一屏：通话构成 + 坐席状态 ---------- */
.row-charts {
  display: grid;
  grid-template-columns: minmax(0, 1.5fr) minmax(0, 1fr);
  align-items: stretch;
  gap: var(--xf-gap);
  min-width: 0;
}

.chart__body {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(0, 1fr);
  flex: 1;
  gap: var(--xf-gap-lg);
  margin-top: var(--xf-gap);
  min-width: 0;
}

.plot {
  display: flex;
  align-items: stretch;
  gap: var(--xf-gap-lg);
  min-width: 0;
}

.bar {
  display: flex;
  flex: 1 1 0;
  flex-direction: column;
  align-items: stretch;
  justify-content: center;
  gap: var(--xf-gap-2xs);
  min-width: 0;
}

.bar__value {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
  text-align: center;
  font-variant-numeric: tabular-nums;
}

.bar__well {
  position: relative;
  display: flex;
  align-items: flex-end;
  justify-content: center;
  height: 108px;
}

/* 基线用伪元素，柱底与轴同一条 1px，不被 padding 推开 */
.bar__well::after {
  content: '';
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  height: 1px;
  background: var(--xf-border);
}

.bar__fill {
  width: 56px;
  max-width: 100%;
  background: var(--xf-primary);
  border-radius: var(--xf-radius-xs) var(--xf-radius-xs) 0 0;
  transition: height 0.2s ease;
}

.bar__label {
  display: flex;
  align-items: baseline;
  justify-content: center;
  gap: var(--xf-gap-2xs);
  font-size: var(--xf-font-sm);
  color: var(--xf-text-1);
  white-space: nowrap;
}

.bar__share {
  font-size: var(--xf-font-xs);
  font-style: normal;
  color: var(--xf-text-3);
}

/* 分流面板与柱图同一张卡，靠 1px 竖线分栏，不再单开卡片 */
.splits {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: var(--xf-gap-md);
  min-width: 0;
  padding-left: var(--xf-gap-lg);
}

.splits::before {
  content: '';
  position: absolute;
  top: 0;
  bottom: 0;
  left: 0;
  width: 1px;
  background: var(--xf-border);
}

.split {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  min-width: 0;
}

.split__top {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.split__label {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.split__value {
  font-size: var(--xf-font-md);
  font-weight: 600;
  color: var(--xf-text-1);
  font-variant-numeric: tabular-nums;
}

.split__foot {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  font-variant-numeric: tabular-nums;
}

.seats {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: space-between;
  gap: var(--xf-gap);
  margin-top: var(--xf-gap);
  min-width: 0;
}

.seat {
  display: grid;
  grid-template-columns: 64px minmax(0, 1fr) 64px;
  align-items: center;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.seat__label {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.seat__value {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-1);
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.seat__value em {
  margin-left: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  font-style: normal;
  color: var(--xf-text-3);
}

/* ---------- 今日 24 小时通话分布（整宽） ---------- */
.row-trend {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  min-width: 0;
}

.trend__body {
  display: flex;
  align-items: flex-end;
  gap: var(--xf-gap-lg);
  margin-top: var(--xf-gap);
  min-width: 0;
}

.trend__plot {
  display: flex;
  flex: 1 1 auto;
  align-items: stretch;
  gap: var(--xf-gap-2xs);
  min-width: 0;
}

/* 一根柱 = 一个小时：上面是数量，中间是两段堆叠，下面是刻度 */
.hbar {
  display: flex;
  flex: 1 1 0;
  flex-direction: column;
  align-items: stretch;
  justify-content: center;
  gap: var(--xf-gap-2xs);
  min-width: 0;
}

.hbar__value {
  height: 16px;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
  text-align: center;
  font-variant-numeric: tabular-nums;
}

.hbar__well {
  position: relative;
  display: flex;
  align-items: flex-end;
  justify-content: center;
  height: 88px;
}

/* 基线用伪元素，和构成图的轴同一套画法 */
.hbar__well::after {
  content: '';
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  height: 1px;
  background: var(--xf-border);
}

.hbar__column {
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  width: 100%;
  height: 100%;
  max-width: 20px;
  min-width: 6px;
}

.hbar__missed {
  background: var(--xf-text-3);
  border-radius: var(--xf-radius-xs) var(--xf-radius-xs) 0 0;
  transition: height 0.2s ease;
}

.hbar__answered {
  background: var(--xf-primary);
  transition: height 0.2s ease;
}

.hbar__tick {
  height: 16px;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  text-align: center;
  font-variant-numeric: tabular-nums;
}

.hbar__tick--on {
  color: var(--xf-text-2);
}

.trend__legend {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  width: 168px;
  min-width: 168px;
  padding-bottom: var(--xf-gap-md);
}

.legend {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
}

.legend__chip {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: var(--xf-radius-xs);
}

.legend__chip--answered {
  background: var(--xf-primary);
}

.legend__chip--missed {
  background: var(--xf-text-3);
}

.legend--hint {
  margin-top: var(--xf-gap-2xs);
  color: var(--xf-text-3);
  line-height: 1.5;
}

/* ---------- 第二屏：实时会话 + 队列 + 资源 ---------- */
.row-live {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  align-items: stretch;
  gap: var(--xf-gap);
  min-width: 0;
}

.phases {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: space-between;
  gap: var(--xf-gap);
  margin-top: var(--xf-gap);
  min-width: 0;
}

.phase {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  min-width: 0;
}

.phase__top {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.phase__label {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--xf-font-sm);
  color: var(--xf-text-1);
}

.phase__value {
  flex: none;
  font-size: var(--xf-font-sm);
  font-weight: 600;
  color: var(--xf-text-1);
  font-variant-numeric: tabular-nums;
}

.queues {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: space-between;
  gap: var(--xf-gap);
  margin-top: var(--xf-gap);
  min-width: 0;
}

.queue {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  min-width: 0;
}

.queue__top {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.queue__name {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--xf-font-sm);
  color: var(--xf-text-1);
}

.queue__meta {
  flex: none;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  font-variant-numeric: tabular-nums;
}

.queue__meta.is-starved {
  color: var(--xf-warn);
}

.resources {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: space-between;
  margin-top: var(--xf-gap);
  min-width: 0;
}

.resource {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
  min-width: 0;
  padding: var(--xf-gap-2xs) var(--xf-gap-2xs);
  border-radius: var(--xf-radius-sm);
  color: inherit;
  text-decoration: none;
  transition: background-color 0.15s ease;
}

.resource:hover {
  background: var(--xf-primary-tint);
}

.resource__name {
  display: flex;
  align-items: baseline;
  gap: var(--xf-gap-2xs);
  min-width: 0;
  font-size: var(--xf-font-sm);
  color: var(--xf-text-1);
}

.resource__note {
  font-size: var(--xf-font-xs);
  font-style: normal;
  color: var(--xf-text-3);
}

.resource__value {
  flex: none;
  font-size: var(--xf-font-sm);
  font-weight: 600;
  color: var(--xf-text-1);
  font-variant-numeric: tabular-nums;
}

/* ---------- 第三、四屏：表格 ---------- */
.recent {
  display: flex;
  flex-direction: column;
  margin-top: var(--xf-gap);
  min-width: 0;
}

.recent__head,
.recent__row {
  display: grid;
  /* 最后一列留白吸收宽屏余量，数据整体左对齐，不把「时长」甩到屏幕最右 */
  grid-template-columns: 88px 72px 200px 88px 120px 88px minmax(0, 1fr);
  align-items: center;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.recent__head {
  position: relative;
  padding-bottom: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.recent__row {
  position: relative;
  padding: var(--xf-gap-xs) 0;
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

/* 表头与行分隔用 1px 伪元素，不占内容盒，六列才能和表头逐列对齐 */
.recent__head::after,
.recent__row::after {
  content: '';
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  height: 1px;
  background: var(--xf-border);
}

.recent__row:last-child::after {
  display: none;
}

.recent__time,
.recent__duration {
  font-variant-numeric: tabular-nums;
}

.recent__time {
  color: var(--xf-text-3);
}

.recent__phone {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--xf-text-1);
}

.recent__ext {
  color: var(--xf-text-3);
}

.recent__duration {
  text-align: right;
}

/* ---------- 断点 ---------- */
@media (max-width: 1400px) {
  .glance {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .glance__cell:nth-child(3n)::after {
    display: none;
  }
}

@media (max-width: 1100px) {
  .row-charts {
    grid-template-columns: minmax(0, 1fr);
  }

  .row-live {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 900px) {
  .onboarding__lead {
    width: 148px;
  }

  .onboarding__why {
    display: none;
  }

  .glance {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  /* 两列时只有偶数格在行尾；三列规则要还原，否则第 3 格的分隔线会缺 */
  .glance__cell:nth-child(3n)::after {
    display: block;
  }

  .glance__cell:nth-child(2n)::after {
    display: none;
  }

  .chart__body {
    grid-template-columns: minmax(0, 1fr);
  }

  /* 手机宽：24 根柱平均只剩 10px 出头，图例挪到图下方一行，柱子保持等高不换行 */
  .trend__body {
    flex-direction: column;
    align-items: stretch;
    gap: var(--xf-gap-xs);
  }

  .trend__legend {
    flex-direction: row;
    flex-wrap: wrap;
    align-items: center;
    width: 100%;
    min-width: 0;
    padding-bottom: 0;
  }

  .hbar__well {
    height: 72px;
  }

  .hbar__column {
    max-width: 14px;
  }

  /* 手机宽每根柱只有 13px：隐藏柱顶数字（会互相挤成一片），峰值改由图例行读 */
  .hbar__value {
    display: none;
  }

  /* 卡片头在窄屏允许折行，标题不被「单位/峰值」挤成两行 */
  .trend .card__head {
    flex-wrap: wrap;
  }

  .trend .card__meta {
    white-space: normal;
  }

  /* 两列时格子只有 160 出头，口径说明允许折行，不要省略成「内部 …」 */
  .glance__sub {
    white-space: normal;
    overflow: visible;
  }

  .splits {
    padding-top: var(--xf-gap);
    padding-left: 0;
  }

  .splits::before {
    top: 0;
    bottom: auto;
    left: 0;
    width: 100%;
    height: 1px;
  }

  .recent__head,
  .recent__row {
    grid-template-columns: 64px 52px minmax(0, 1fr) 88px;
  }

  .recent__ext,
  .recent__duration {
    display: none;
  }
}
</style>
