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
  type CdrRecord
} from '@/apis/cdr'
import { getAiStatus } from '@/apis/model'
import { pageSeats } from '@/apis/seat'
import { fetchRealtimeMonitor } from '@/apis/monitor'
import { getCurrentTenant, pageTenants, type PlatformTenant } from '@/apis/platform'
import { pageUsers } from '@/apis/systemUser'
import { pageTrunks, TRUNK_TYPE_OPTIONS, type CallTrunk } from '@/apis/trunk'
import { pageNumbers } from '@/apis/number'
import { pageDids } from '@/apis/did'
import { pageSkillGroups } from '@/apis/skill'
import { pageOutboundTasks } from '@/apis/outbound'
import { getUser, isTenantScope } from '@/utils/auth'
import { dashboardHero, resetDashboardHero } from '@/composables/useDashboardHero'

const user = getUser()
const scopedToken = isTenantScope()
const tenantContext = scopedToken || (!!user?.tenantCode && user.tenantCode !== '000000')
const tenantEntry = tenantContext ? '/system/org' : '/platform/tenant'
const loading = ref(false)
const updatedAt = ref('')
const narrow = ref(window.innerWidth <= 1200)

/** 顶栏欢迎区跟随页面刷新状态，刷新按钮仍调用本页 load */
watch(
  [updatedAt, loading],
  () => {
    dashboardHero.updatedAt = updatedAt.value
    dashboardHero.loading = loading.value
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
const calls = ref({ total: 0, answered: 0, inbound: 0, outbound: 0, inner: 0, transfer: 0, answerRate: 0, aiRate: 0, avgSeconds: 0 })
const live = ref({ sessions: 0, queues: [] as Array<{ skillId: string | number; queueName: string; showName: string; members: number; available: number; paused: number }> })
const tenants = ref<PlatformTenant[]>([])
const tenantTotal = ref(0)
const tenantEnabled = ref(0)
const usersTotal = ref(0)
const lines = ref<LineRow[]>([])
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
  outbound: false,
  recent: false,
  ai: false
})

const shortcuts = [
  { title: '坐席管理', desc: '坐席、分机与状态', path: '/calling/seat' },
  { title: '号码管理', desc: '号码池与 DID', path: '/calling/number' },
  { title: '外呼任务', desc: '任务、名单与进度', path: '/calling/outbound' },
  { title: 'IVR 流程', desc: '流程、节点与语音', path: '/ivr/flow' }
]

const kpis = computed(() => [
  {
    key: 'tenant',
    label: tenantContext ? '当前租户' : '租户（公司组）',
    value: sourceOk.value.tenants ? String(tenantTotal.value) : '—',
    sub: sourceOk.value.tenants
      ? tenantContext
        ? scopedToken
          ? '平台签发的租户作用域'
          : '当前登录租户'
        : `启用 ${tenantEnabled.value}`
      : '租户数据未取到',
    to: tenantEntry
  },
  {
    key: 'user',
    label: '后台用户',
    value: sourceOk.value.users ? String(usersTotal.value) : '—',
    sub: sourceOk.value.users ? '账号总数' : '用户数据未取到',
    to: '/system/user'
  },
  {
    key: 'seat',
    label: '坐席在线',
    value: sourceOk.value.monitor
      ? `${seatSummary.value.online} / ${seatSummary.value.total}`
      : sourceOk.value.seats
        ? `— / ${seatSummary.value.total}`
        : '—',
    sub: sourceOk.value.monitor ? '在线 / 总数' : '在线状态未取到',
    to: '/calling/seat'
  },
  {
    key: 'call',
    label: '今日通话',
    value: sourceOk.value.calls ? String(calls.value.total) : '—',
    sub: sourceOk.value.calls
      ? `接通率 ${formatRate(calls.value.answerRate)} · 均长 ${formatDuration(calls.value.avgSeconds)}`
      : '通话数据未取到',
    to: '/calling/cdr'
  },
  {
    key: 'ai',
    label: 'AI 完成率',
    value: sourceOk.value.calls ? formatRate(calls.value.aiRate) : '—',
    sub: sourceOk.value.calls ? 'AI 独立完成占比' : '通话数据未取到',
    to: '/ivr/model'
  },
  {
    key: 'live',
    label: '进行中会话',
    value: sourceOk.value.monitor ? String(live.value.sessions) : '—',
    sub: sourceOk.value.monitor ? 'AI 实时通道' : '实时会话未取到',
    to: '/calling/monitor'
  }
])

const seatRows = computed(() => [
  { label: '空闲', value: seatSummary.value.idle, tone: 'good' },
  { label: '通话中', value: seatSummary.value.busy, tone: 'busy' },
  { label: '小休', value: seatSummary.value.rest, tone: 'warn' },
  { label: '话后处理', value: seatSummary.value.afterCall, tone: 'muted' },
  { label: '离线', value: Math.max(0, seatSummary.value.total - seatSummary.value.online), tone: 'muted' }
])

const maxSeat = computed(() => Math.max(1, ...seatRows.value.map((row) => row.value)))

const callMix = computed(() => [
  { label: '呼入', value: calls.value.inbound },
  { label: '呼出', value: calls.value.outbound },
  { label: '内部', value: calls.value.inner },
  { label: '转人工', value: calls.value.transfer }
])

const lineScroll = computed(() => (lines.value.length > 7 ? { y: 280 } : {}))

const lineCalls = computed(() => lines.value.reduce((sum, line) => sum + line.todayTotal, 0))

const lineColumns = computed(() => {
  if (narrow.value) {
    return [
      { title: '线路', dataIndex: 'name', ellipsis: true },
      { title: '今日呼叫', key: 'todayTotal', width: 84 },
      { title: '接通率', key: 'todayRate', width: 84 },
      { title: '状态', key: 'enabled', width: 72 }
    ]
  }
  return [
    { title: '线路', dataIndex: 'name', ellipsis: true },
    { title: '类型', key: 'trunkType', width: 88 },
    { title: '并发上限', key: 'maxContacts', width: 96 },
    { title: '今日呼叫', key: 'todayTotal', width: 96 },
    { title: '接通', key: 'todayAnswered', width: 80 },
    { title: '未接', key: 'todayMissed', width: 80 },
    { title: '均长', key: 'todayAvg', width: 88 },
    { title: '接通率', key: 'todayRate', width: 88 },
    { title: '状态', key: 'enabled', width: 80 }
  ]
})

const tenantColumns = computed(() => {
  if (narrow.value) {
    return [
      { title: '租户', dataIndex: 'tenantName', ellipsis: true },
      { title: '状态', key: 'enabled', width: 64 },
      { title: '坐席', key: 'seatCount', width: 64 },
      { title: '线路', key: 'trunkCount', width: 64 }
    ]
  }
  return [
    { title: '租户', dataIndex: 'tenantName', ellipsis: true },
    { title: '编码', dataIndex: 'tenantCode', width: 110 },
    { title: '状态', key: 'enabled', width: 88 },
    { title: '坐席', key: 'seatCount', width: 80 },
    { title: '线路', key: 'trunkCount', width: 80 },
    { title: 'DID', key: 'didCount', width: 80 },
    { title: '账号额度', key: 'accountNumber', width: 100 }
  ]
})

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

function callResultLabel(record: CdrRecord) {
  if (!record.hangupTime && (record.state ?? 0) < 10) return '通话中'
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
  loading.value = true
  const start = dayjs().startOf('day').format('YYYY-MM-DD HH:mm:ss')
  const end = dayjs().endOf('day').format('YYYY-MM-DD HH:mm:ss')
  const failed: string[] = []

  const [cdrRes, monitorRes, seatRes, userRes, tenantRes, trunkRes, lineReportRes, numberRes, didRes, skillRes, outboundRes, recentRes, aiRes] =
    await Promise.allSettled([
      getCdrStats(dayjs().format('YYYY-MM-DD')),
      fetchRealtimeMonitor(),
      pageSeats({ pageNum: 1, pageSize: 1 }),
      pageUsers({ pageNum: 1, pageSize: 1 }),
      tenantContext ? getCurrentTenant() : pageTenants({ pageNum: 1, pageSize: 200 }),
      pageTrunks({ pageNum: 1, pageSize: 200 }),
      reportCdr('line', { beginTime: start, endTime: end }),
      pageNumbers({ pageNum: 1, pageSize: 1 }),
      pageDids({ pageNum: 1, pageSize: 1 }),
      pageSkillGroups({ pageNum: 1, pageSize: 1 }),
      pageOutboundTasks({ status: 1, pageNum: 1, pageSize: 1 }),
      pageCdrRecords({ pageNum: 1, pageSize: 6, beginTime: start, endTime: end }),
      getAiStatus()
    ])

  if (cdrRes.status === 'fulfilled') {
    sourceOk.value.calls = true
    const data = cdrRes.value.data
    calls.value = {
      total: data?.totalCalls ?? 0,
      answered: data?.answeredCalls ?? 0,
      inbound: data?.inboundCalls ?? 0,
      outbound: data?.outboundCalls ?? 0,
      inner: data?.innerCalls ?? 0,
      transfer: data?.transferCalls ?? 0,
      answerRate: data?.answerRate ?? 0,
      aiRate: data?.aiRate ?? 0,
      avgSeconds: data?.avgDurationSeconds ?? 0
    }
  } else {
    sourceOk.value.calls = false
    failed.push('今日通话')
  }

  if (monitorRes.status === 'fulfilled') {
    sourceOk.value.monitor = true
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
  } else {
    sourceOk.value.monitor = false
    failed.push('实时坐席')
    if (seatRes.status === 'fulfilled') {
      seatSummary.value.total = seatRes.value.data?.total ?? 0
    }
  }
  sourceOk.value.seats = seatRes.status === 'fulfilled'

  if (userRes.status === 'fulfilled') {
    sourceOk.value.users = true
    usersTotal.value = userRes.value.data?.total ?? 0
  } else {
    sourceOk.value.users = false
    failed.push('用户')
  }

  if (tenantRes.status === 'fulfilled') {
    sourceOk.value.tenants = true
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
    // 租户身份看不到平台视角，不当作故障
    sourceOk.value.tenants = false
    tenants.value = []
    tenantTotal.value = 0
    tenantEnabled.value = 0
  }

  const lineStats = new Map<string, CdrDimensionStat>()
  if (lineReportRes.status === 'fulfilled') {
    for (const row of lineReportRes.value.data ?? []) {
      lineStats.set(row.key, row)
    }
  } else {
    failed.push('线路报表')
  }

  if (trunkRes.status === 'fulfilled') {
    sourceOk.value.trunks = true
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
    sourceOk.value.trunks = false
    failed.push('线路')
  }

  sourceOk.value.numbers = numberRes.status === 'fulfilled'
  sourceOk.value.dids = didRes.status === 'fulfilled'
  sourceOk.value.skills = skillRes.status === 'fulfilled'
  sourceOk.value.outbound = outboundRes.status === 'fulfilled'
  resources.value.number = numberRes.status === 'fulfilled' ? numberRes.value.data?.total ?? 0 : 0
  resources.value.did = didRes.status === 'fulfilled' ? didRes.value.data?.total ?? 0 : 0
  resources.value.skill = skillRes.status === 'fulfilled' ? skillRes.value.data?.total ?? 0 : 0
  resources.value.outboundRunning = outboundRes.status === 'fulfilled' ? outboundRes.value.data?.total ?? 0 : 0

  if (recentRes.status === 'fulfilled') {
    sourceOk.value.recent = true
    recentCalls.value = recentRes.value.data?.list ?? []
  } else {
    sourceOk.value.recent = false
    recentCalls.value = []
    failed.push('最近通话')
  }

  if (aiRes.status === 'fulfilled') {
    sourceOk.value.ai = true
    aiConfigured.value = aiRes.value.data?.configured ?? null
  } else {
    sourceOk.value.ai = false
    aiConfigured.value = null
    failed.push('AI 状态')
  }

  warning.value = failed.length ? `部分数据未取到：${failed.join('、')}（其余照常）` : ''
  updatedAt.value = dayjs().format('HH:mm:ss')
  loading.value = false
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
    <a-spin :spinning="loading">
      <div class="stack">
      <div class="kpis">
        <RouterLink v-for="item in kpis" :key="item.key" :to="item.to" class="xf-card kpi">
          <div class="kpi__label">{{ item.label }}</div>
          <div class="kpi__value">{{ item.value }}</div>
          <div class="kpi__sub">{{ item.sub }}</div>
        </RouterLink>
      </div>

      <p v-if="warning" class="warn">{{ warning }}</p>

      <a-alert v-if="aiConfigured === false" type="warning" show-icon class="ai-alert">
        <template #message>AI 模型未配置，AI 通话与完成率会保持 0</template>
        <template #action>
          <RouterLink to="/ivr/model" class="ai-alert__link">去配置</RouterLink>
        </template>
      </a-alert>

      <div class="grid">
        <div class="main">
          <div class="xf-card">
            <div class="card__head">
              <h3 class="card__title">线路运行</h3>
              <span class="card__meta">
                {{ sourceOk.trunks ? `启用 ${resources.trunkEnabled} / 共 ${resources.trunk} 条 · 今日 ${lineCalls} 通` : '线路数据未取到' }}
              </span>
            </div>
            <a-table
              :columns="lineColumns"
              :data-source="lines"
              :pagination="false"
              :scroll="lineScroll"
              row-key="id"
              size="small"
              class="line-table"
            >
              <template #bodyCell="{ column, record }">
                <template v-if="column.key === 'trunkType'">{{ trunkTypeLabel(record.trunkType) }}</template>
                <template v-else-if="column.key === 'maxContacts'">{{ record.maxContacts ?? '—' }}</template>
                <template v-else-if="column.key === 'todayTotal'">{{ record.todayTotal }}</template>
                <template v-else-if="column.key === 'todayAnswered'">{{ record.todayAnswered }}</template>
                <template v-else-if="column.key === 'todayMissed'">{{ record.todayMissed }}</template>
                <template v-else-if="column.key === 'todayAvg'">{{ record.todayAvg ? formatDuration(record.todayAvg) : '—' }}</template>
                <template v-else-if="column.key === 'todayRate'">{{ formatRate(record.todayRate) }}</template>
                <template v-else-if="column.key === 'enabled'">
                  <a-tag :color="record.enabled ? 'green' : 'default'">{{ record.enabled ? '启用' : '停用' }}</a-tag>
                </template>
              </template>
              <template #emptyText>
                <a-empty :description="sourceOk.trunks ? '还没有配置中继线路' : '线路数据暂时取不到，稍后自动重试'" />
              </template>
            </a-table>

            <div v-if="sourceOk.calls" class="line-foot">
              <div v-for="row in callMix" :key="row.label" class="foot-item">
                <span class="foot-item__label">{{ row.label }}</span>
                <span class="foot-item__value">{{ row.value }}</span>
              </div>
              <div class="foot-item">
                <span class="foot-item__label">接通</span>
                <span class="foot-item__value">{{ calls.answered }}</span>
              </div>
            </div>
            <p v-else class="card__empty">今日通话构成暂时取不到，稍后自动重试</p>
          </div>

          <div class="xf-card">
            <div class="card__head">
              <h3 class="card__title">资源配置</h3>
              <span class="card__meta">号码池 · DID · 技能组 · 外呼任务</span>
            </div>
            <div class="resources">
              <div class="resource">
                <span class="resource__label">线路</span>
                <span class="resource__value">{{ sourceOk.trunks ? `${resources.trunkEnabled} / ${resources.trunk}` : '—' }}</span>
              </div>
              <div class="resource">
                <span class="resource__label">号码</span>
                <span class="resource__value">{{ sourceOk.numbers ? resources.number : '—' }}</span>
              </div>
              <div class="resource">
                <span class="resource__label">DID</span>
                <span class="resource__value">{{ sourceOk.dids ? resources.did : '—' }}</span>
              </div>
              <div class="resource">
                <span class="resource__label">技能组</span>
                <span class="resource__value">{{ sourceOk.skills ? resources.skill : '—' }}</span>
              </div>
              <div class="resource">
                <span class="resource__label">进行中任务</span>
                <span class="resource__value">{{ sourceOk.outbound ? resources.outboundRunning : '—' }}</span>
              </div>
            </div>
          </div>
        </div>

        <div class="side">
          <div class="xf-card">
            <div class="card__head">
              <h3 class="card__title">坐席状态</h3>
              <span class="card__meta">{{ sourceOk.monitor ? `在线 ${seatSummary.online} / ${seatSummary.total}` : '实时数据未取到' }}</span>
            </div>
            <div v-if="sourceOk.monitor" class="seats">
              <div v-for="row in seatRows" :key="row.label" class="seat">
                <span class="seat__label">{{ row.label }}</span>
                <div class="seat__bar">
                  <div class="seat__fill" :class="`is-${row.tone}`" :style="{ width: `${(row.value / maxSeat) * 100}%` }" />
                </div>
                <span class="seat__value">{{ row.value }}</span>
              </div>
            </div>
            <p v-else class="card__empty">实时坐席状态暂时取不到，稍后自动重试</p>
          </div>

          <div class="xf-card">
            <div class="card__head">
              <h3 class="card__title">队列与实时会话</h3>
              <span class="card__meta">{{ sourceOk.monitor ? `进行中 ${live.sessions}` : '—' }}</span>
            </div>
            <div v-if="sourceOk.monitor && live.queues.length" class="queues">
              <div v-for="queue in live.queues" :key="queue.skillId" class="queue">
                <span class="queue__name">{{ queue.showName || queue.queueName }}</span>
                <span class="queue__meta">可用 {{ queue.available }} / 成员 {{ queue.members }}</span>
              </div>
            </div>
            <p v-else class="card__empty">{{ sourceOk.monitor ? '暂无技能组队列' : '实时会话暂时取不到，稍后自动重试' }}</p>
          </div>
        </div>
      </div>

      <div class="xf-card">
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
      </div>

      <div class="xf-card">
        <div class="card__head">
          <h3 class="card__title">快捷操作</h3>
          <span class="card__meta">常用入口</span>
        </div>
        <div class="shortcuts">
          <RouterLink v-for="item in shortcuts" :key="item.path" :to="item.path" class="shortcut">
            <span class="shortcut__title">{{ item.title }}</span>
            <span class="shortcut__desc">{{ item.desc }}</span>
          </RouterLink>
        </div>
      </div>

      <div v-if="tenants.length" class="xf-card">
        <div class="card__head">
          <h3 class="card__title">租户用量</h3>
          <span class="card__meta">共 {{ tenantTotal }} 个租户 · 启用 {{ tenantEnabled }} 个</span>
        </div>
        <a-table
          :columns="tenantColumns"
          :data-source="tenants"
          :pagination="false"
          :scroll="{ y: 200 }"
          row-key="tenantCode"
          size="small"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'enabled'">
              <a-tag :color="record.enabled ? 'green' : 'default'">{{ record.enabled ? '启用' : '停用' }}</a-tag>
            </template>
            <template v-else-if="column.key === 'seatCount' || column.key === 'trunkCount' || column.key === 'didCount'">
              {{ record[column.key] ?? '—' }}
            </template>
            <template v-else-if="column.key === 'accountNumber'">
              {{ record.accountNumber === -1 ? '不限' : record.accountNumber ?? '—' }}
            </template>
          </template>
        </a-table>
      </div>
      </div>
    </a-spin>
  </div>
</template>

<style scoped lang="less">
/* 页面统一紧凑口径：卡片内边距 16，区块间距 12，卡片内标题到内容 12 */
.xf-page .xf-card {
  padding: var(--xf-gap-md);
}

.stack {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap);
  min-width: 0;
}

/* KPI 六列等宽，宽屏不拉伸单卡、窄屏按断点降列 */
.kpis {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: var(--xf-gap);
  width: 100%;
  min-width: 0;
}

/* KPI 数字与标签上下左右居中，六块等高 */
.xf-page .kpi {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-width: 0;
  padding: var(--xf-gap) var(--xf-gap);
  text-align: center;
  color: inherit;
  text-decoration: none;
  transition: border-color 0.15s ease;
}

.xf-page .kpi:hover {
  border-color: var(--xf-primary);
}

.kpi__label {
  font-size: var(--xf-font-xs);
  line-height: 16px;
  color: var(--xf-text-3);
}

.kpi__value {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xl);
  line-height: 26px;
  font-weight: 600;
  color: var(--xf-text-1);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 100%;
}

.kpi__sub {
  margin-top: var(--xf-gap-hair);
  font-size: var(--xf-font-xs);
  line-height: 16px;
  color: var(--xf-text-2);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 100%;
}

.grid {
  display: grid;
  grid-template-columns: minmax(0, 2fr) minmax(280px, 1fr);
  align-items: start;
  gap: var(--xf-gap);
  min-width: 0;
}

.main {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap);
  min-width: 0;
}

.side {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap);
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

.card__empty {
  margin: var(--xf-gap-md) 0 0;
  font-size: var(--xf-font-sm);
  color: var(--xf-text-3);
}

.line-table {
  margin-top: var(--xf-gap);
}

/* 线路卡底部四项通话构成，用一条细线分隔，不再单开一张卡 */
.line-foot {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  align-items: center;
  margin-top: var(--xf-gap);
  padding-top: var(--xf-gap);
  border-top: 1px solid var(--xf-border);
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.foot-item {
  display: flex;
  align-items: baseline;
  justify-content: center;
  gap: var(--xf-gap-2xs);
  min-width: 0;
}

.foot-item__label {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.foot-item__value {
  font-size: var(--xf-font-md);
  font-weight: 600;
  color: var(--xf-text-1);
  font-variant-numeric: tabular-nums;
}

.seats {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
  margin-top: var(--xf-gap);
}

.seat {
  display: grid;
  grid-template-columns: 64px minmax(0, 1fr) 40px;
  align-items: center;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.seat__label {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
}

.seat__bar {
  height: 8px;
  border-radius: var(--xf-radius-xs);
  background: var(--xf-bg);
  overflow: hidden;
}

.seat__fill {
  height: 100%;
  border-radius: var(--xf-radius-xs);
  transition: width 0.2s ease;

  &.is-good {
    background: var(--xf-success);
  }

  &.is-busy {
    background: var(--xf-primary);
  }

  &.is-warn {
    background: var(--xf-warn);
  }

  &.is-muted {
    background: var(--xf-border);
  }
}

.seat__value {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-1);
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.queues {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
  margin-top: var(--xf-gap);
}

.queue {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
  min-width: 0;
  padding: var(--xf-gap-xs) var(--xf-gap);
  border-radius: var(--xf-radius-sm);
  background: var(--xf-bg);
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

.resources {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: var(--xf-gap-xs);
  margin-top: var(--xf-gap);
  min-width: 0;
}

.resource {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--xf-gap-hair);
  min-width: 0;
  padding: var(--xf-gap-xs) var(--xf-gap-2xs);
  text-align: center;
}

.resource__label {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.resource__value {
  font-size: var(--xf-font-md);
  font-weight: 600;
  color: var(--xf-text-1);
  font-variant-numeric: tabular-nums;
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

.ai-alert {
  margin: 0;
}

.ai-alert__link {
  font-size: var(--xf-font-xs);
  color: var(--xf-primary);
  text-decoration: none;
}

.ai-alert__link:hover {
  color: var(--xf-primary-hover);
}

.recent {
  display: flex;
  flex-direction: column;
  margin-top: var(--xf-gap);
  min-width: 0;
}

.recent__head,
.recent__row {
  display: grid;
  grid-template-columns: 72px 60px minmax(0, 1fr) 72px 100px 64px;
  align-items: center;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.recent__head {
  padding-bottom: var(--xf-gap-xs);
  border-bottom: 1px solid var(--xf-border);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.recent__row {
  padding: var(--xf-gap-xs) 0;
  border-bottom: 1px solid var(--xf-border);
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.recent__row:last-child {
  border-bottom: 0;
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

.shortcuts {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--xf-gap-xs);
  margin-top: var(--xf-gap);
  min-width: 0;
}

.shortcut {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: var(--xf-gap-hair);
  min-width: 0;
  padding: var(--xf-gap) var(--xf-gap-md);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  background: var(--xf-bg);
  text-decoration: none;
  transition: border-color 0.15s ease, background-color 0.15s ease;
}

.shortcut:hover {
  border-color: var(--xf-primary);
  background: var(--xf-primary-tint);
}

.shortcut__title {
  font-size: var(--xf-font-sm);
  font-weight: 600;
  color: var(--xf-text-1);
}

.shortcut__desc {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.warn {
  margin: 0;
  font-size: var(--xf-font-xs);
  color: var(--xf-warn);
}

@media (min-width: 1800px) {
  .grid {
    grid-template-columns: minmax(0, 1.6fr) minmax(360px, 1fr);
  }
}

@media (max-width: 1400px) {
  .kpis {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 900px) {
  .kpis {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .resources {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .line-foot {
    grid-template-columns: repeat(3, minmax(0, 1fr));
    row-gap: var(--xf-gap-xs);
  }

  .recent__head,
  .recent__row {
    grid-template-columns: 64px 52px minmax(0, 1fr) 88px;
  }

  .recent__ext,
  .recent__duration {
    display: none;
  }

  .shortcuts {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 600px) {
  .shortcuts {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
