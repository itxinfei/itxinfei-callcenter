import { computed, ref, watch } from 'vue'
import dayjs from 'dayjs'
import {
  getCdrStats,
  pageCdrRecords,
  reportCdr,
  type CdrDimensionStat,
  type CdrRecord
} from '@/apis/cdr'
import { getAiStatus } from '@/apis/model'
import { pageSeats, type Seat } from '@/apis/seat'
import { fetchRealtimeMonitor, type RealtimeSession } from '@/apis/monitor'
import { getCurrentTenant, pageTenants, type PlatformTenant } from '@/apis/platform'
import { pageUsers } from '@/apis/systemUser'
import { pageTrunks, type CallTrunk } from '@/apis/trunk'
import { pageNumbers } from '@/apis/number'
import { pageDids } from '@/apis/did'
import { pageSkillGroups } from '@/apis/skill'
import { pageRoutes } from '@/apis/route'
import { pageIvrFlows } from '@/apis/ivrFlow'
import { pageOutboundTasks } from '@/apis/outbound'
import { getUser, isTenantScope } from '@/utils/auth'
import { dashboardHero } from '@/composables/useDashboardHero'
import {
  buildCallBars,
  buildGlance,
  buildOnboardingSteps,
  buildPhaseGroups,
  buildQueueRows,
  buildResourceRows,
  buildSeatRows,
  buildSplits,
  buildTrend,
  buildTrendPeak,
  callDuration,
  callResultLabel,
  callTimeLabel,
  formatCount,
  formatDuration,
  formatRate,
  isOnboardingReady,
  trunkTypeLabel,
  callTypeLabel,
  type DashboardCallSummary,
  type DashboardLiveOverview,
  type DashboardQueueLite,
  type DashboardResourceSummary,
  type DashboardSeatSummary,
  type DashboardSourceOk,
  type LineRow
} from '../dashboard-shared'

/** 轮询间隔：与实时监控口径一致，页面可见时才拉 */
const REFRESH_INTERVAL = 15000

/**
 * 看板数据层：取数、可用性标记、各区块派生数据全收在一处。
 * 页面只做编排（顶栏联动、生命周期）与渲染，行为口径一字未改。
 */
export function useDashboardData() {
  const user = getUser()
  const scopedToken = isTenantScope()
  const tenantContext = scopedToken || (!!user?.tenantCode && user.tenantCode !== '000000')
  /** 坐席数必须标口径范围（全域 / 本租户），和坐席工作台、实时监控对得上 */
  const scopeWord = tenantContext ? '本租户' : '全域'
  const tenantEntry = tenantContext ? '/system/org' : '/platform/tenant'

  const loading = ref(false)
  const updatedAt = ref('')
  const warning = ref('')
  const narrow = ref(window.innerWidth <= 1200)
  let inFlight = false
  let timer: number | undefined

  function syncNarrow() {
    narrow.value = window.innerWidth <= 1200
  }

  const seatSummary = ref<DashboardSeatSummary>({ total: 0, online: 0, idle: 0, busy: 0, rest: 0, afterCall: 0 })
  const calls = ref<DashboardCallSummary>({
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
    hourly: []
  })
  const live = ref<DashboardLiveOverview>({ sessions: 0, queues: [] })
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
  const resources = ref<DashboardResourceSummary>({ trunk: 0, trunkEnabled: 0, number: 0, did: 0, skill: 0, outboundRunning: 0 })
  const recentCalls = ref<CdrRecord[]>([])
  const aiConfigured = ref<boolean | null>(null)

  const sourceOk = ref<DashboardSourceOk>({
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
  function setSource(key: keyof DashboardSourceOk, ok: boolean) {
    if (ok) {
      sourceOk.value[key] = true
    } else if (!updatedAt.value) {
      sourceOk.value[key] = false
    }
  }

  const glance = computed(() =>
    buildGlance({
      calls: calls.value,
      seat: seatSummary.value,
      live: live.value,
      callsOk: sourceOk.value.calls,
      monitorOk: sourceOk.value.monitor
    })
  )

  const callBars = computed(() => buildCallBars(calls.value))
  const splits = computed(() => buildSplits(calls.value))
  const trend = computed(() => buildTrend(calls.value.hourly ?? []))
  const trendPeak = computed(() => buildTrendPeak(calls.value.hourly ?? []))
  const seatRows = computed(() => buildSeatRows(seatSummary.value))
  const seatTotal = computed(() => seatSummary.value.total)
  const phaseGroups = computed(() => buildPhaseGroups(liveSessions.value))
  const phaseTotal = computed(() => liveSessions.value.length)
  const longestSession = computed(() => liveSessions.value.reduce((max, session) => Math.max(max, session.durationSeconds ?? 0), 0))

  const queueRows = computed(() => buildQueueRows(live.value.queues))
  const queueRest = computed(() => Math.max(0, live.value.queues.length - queueRows.value.length))
  const queuePaused = computed(() => live.value.queues.reduce((sum, row) => sum + (row.paused ?? 0), 0))

  const resourceRows = computed(() =>
    buildResourceRows({
      resources: resources.value,
      sourceOk: sourceOk.value,
      tenantEnabled: tenantEnabled.value,
      tenantTotal: tenantTotal.value,
      tenantEntry,
      usersTotal: usersTotal.value
    })
  )

  const onboardingSteps = computed(() =>
    buildOnboardingSteps({
      seat: seatSummary.value,
      seats: onboardingSeats.value,
      resources: resources.value,
      routeTotal: routeTotal.value,
      flowTotal: flowTotal.value,
      calls: calls.value
    })
  )
  const onboardingDoneCount = computed(() => onboardingSteps.value.filter((step) => step.done).length)
  const onboardingDone = computed(() => onboardingDoneCount.value === onboardingSteps.value.length)
  const currentOnboardingStep = computed(
    () => onboardingSteps.value.find((step) => !step.done) ?? onboardingSteps.value[onboardingSteps.value.length - 1]
  )
  const onboardingReady = computed(() => isOnboardingReady(sourceOk.value))
  const showOnboarding = computed(() => onboardingReady.value && (!onboardingDone.value || onboardingReopened.value))

  watch(
    onboardingDone,
    (done) => {
      dashboardHero.onboardingDone = done
      if (done) onboardingReopened.value = false
    },
    { immediate: true }
  )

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
        queues: (data?.queues ?? []).map((queue: DashboardQueueLite) => ({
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
      const list: CallTrunk[] = trunkRes.value.data?.list ?? []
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
    }, REFRESH_INTERVAL)
  }

  function stopRefresh() {
    window.clearInterval(timer)
  }

  return {
    // 基础状态
    loading,
    updatedAt,
    warning,
    narrow,
    // 原始数据
    calls,
    seatSummary,
    live,
    liveSessions,
    tenants,
    tenantTotal,
    tenantEnabled,
    usersTotal,
    lines,
    unroutedToday,
    resources,
    recentCalls,
    aiConfigured,
    sourceOk,
    // 口径文案
    scopeWord,
    // 派生数据
    glance,
    callBars,
    splits,
    trend,
    trendPeak,
    seatRows,
    seatTotal,
    phaseGroups,
    phaseTotal,
    longestSession,
    queueRows,
    queueRest,
    queuePaused,
    resourceRows,
    onboardingSteps,
    onboardingDoneCount,
    onboardingDone,
    currentOnboardingStep,
    showOnboarding,
    onboardingReopened,
    // 动作
    load,
    scheduleRefresh,
    stopRefresh,
    syncNarrow,
    // 传给子组件的纯函数
    formatCount,
    formatRate,
    formatDuration,
    trunkTypeLabel,
    callTypeLabel,
    callResultLabel,
    callTimeLabel,
    callDuration
  }
}
