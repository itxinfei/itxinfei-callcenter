<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import dayjs from 'dayjs'
import { getCdrStats, reportCdr, type CdrDimensionStat } from '@/apis/cdr'
import { pageSeats } from '@/apis/seat'
import { fetchRealtimeMonitor } from '@/apis/monitor'
import { pageTenants, type PlatformTenant } from '@/apis/platform'
import { pageUsers } from '@/apis/systemUser'
import { pageTrunks, TRUNK_TYPE_OPTIONS, type CallTrunk } from '@/apis/trunk'
import { pageNumbers } from '@/apis/number'
import { pageDids } from '@/apis/did'
import { pageSkillGroups } from '@/apis/skill'
import { pageOutboundTasks } from '@/apis/outbound'
import { getUser } from '@/utils/auth'
import { dashboardHero, resetDashboardHero } from '@/composables/useDashboardHero'

const user = getUser()
const loading = ref(false)
const updatedAt = ref('')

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
type LineRow = CallTrunk & { todayTotal: number; todayRate: number | null }

const seatSummary = ref({ total: 0, online: 0, idle: 0, busy: 0, rest: 0, afterCall: 0 })
const calls = ref({ total: 0, answered: 0, inbound: 0, outbound: 0, inner: 0, transfer: 0, answerRate: 0, aiRate: 0, avgSeconds: 0 })
const live = ref({ sessions: 0, queues: [] as Array<{ skillId: string | number; queueName: string; showName: string; members: number; available: number; paused: number }> })
const tenants = ref<PlatformTenant[]>([])
const tenantTotal = ref(0)
const tenantEnabled = ref(0)
const usersTotal = ref(0)
const lines = ref<LineRow[]>([])
const resources = ref({ trunk: 0, trunkEnabled: 0, number: 0, did: 0, skill: 0, outboundRunning: 0 })

const kpis = computed(() => [
  { key: 'tenant', label: '租户（公司组）', value: String(tenantTotal.value), sub: `启用 ${tenantEnabled.value}` },
  { key: 'user', label: '后台用户', value: String(usersTotal.value), sub: '账号总数' },
  { key: 'seat', label: '坐席在线', value: `${seatSummary.value.online} / ${seatSummary.value.total}`, sub: '在线 / 总数' },
  { key: 'call', label: '今日通话', value: String(calls.value.total), sub: `接通率 ${formatRate(calls.value.answerRate)} · 均长 ${formatDuration(calls.value.avgSeconds)}` },
  { key: 'ai', label: 'AI 完成率', value: formatRate(calls.value.aiRate), sub: 'AI 独立完成占比' },
  { key: 'live', label: '进行中会话', value: String(live.value.sessions), sub: 'AI 实时通道' }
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

const lineColumns = [
  { title: '线路', dataIndex: 'name', ellipsis: true },
  { title: '类型', key: 'trunkType', width: 88 },
  { title: '并发上限', key: 'maxContacts', width: 96 },
  { title: '今日呼叫', key: 'todayTotal', width: 96 },
  { title: '接通率', key: 'todayRate', width: 96 },
  { title: '状态', key: 'enabled', width: 88 }
]

const tenantColumns = [
  { title: '租户', dataIndex: 'tenantName', ellipsis: true },
  { title: '编码', dataIndex: 'tenantCode', width: 110 },
  { title: '状态', key: 'enabled', width: 88 },
  { title: '坐席', key: 'seatCount', width: 80 },
  { title: '线路', key: 'trunkCount', width: 80 },
  { title: 'DID', key: 'didCount', width: 80 },
  { title: '账号额度', key: 'accountNumber', width: 100 }
]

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

async function load() {
  if (inFlight) return
  inFlight = true
  loading.value = true
  const start = dayjs().startOf('day').format('YYYY-MM-DD HH:mm:ss')
  const end = dayjs().endOf('day').format('YYYY-MM-DD HH:mm:ss')
  const failed: string[] = []

  const [cdrRes, monitorRes, seatRes, userRes, tenantRes, trunkRes, lineReportRes, numberRes, didRes, skillRes, outboundRes] =
    await Promise.allSettled([
      getCdrStats(dayjs().format('YYYY-MM-DD')),
      fetchRealtimeMonitor(),
      pageSeats({ pageNum: 1, pageSize: 1 }),
      pageUsers({ pageNum: 1, pageSize: 1 }),
      pageTenants({ pageNum: 1, pageSize: 200 }),
      pageTrunks({ pageNum: 1, pageSize: 200 }),
      reportCdr('line', { beginTime: start, endTime: end }),
      pageNumbers({ pageNum: 1, pageSize: 1 }),
      pageDids({ pageNum: 1, pageSize: 1 }),
      pageSkillGroups({ pageNum: 1, pageSize: 1 }),
      pageOutboundTasks({ status: 1, pageNum: 1, pageSize: 1 })
    ])

  if (cdrRes.status === 'fulfilled') {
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
    failed.push('今日通话')
  }

  if (monitorRes.status === 'fulfilled') {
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
    failed.push('实时坐席')
    if (seatRes.status === 'fulfilled') {
      seatSummary.value.total = seatRes.value.data?.total ?? 0
    }
  }

  if (userRes.status === 'fulfilled') {
    usersTotal.value = userRes.value.data?.total ?? 0
  } else {
    failed.push('用户')
  }

  if (tenantRes.status === 'fulfilled') {
    const data = tenantRes.value.data
    tenants.value = data?.list ?? []
    tenantTotal.value = data?.total ?? tenants.value.length
    tenantEnabled.value = tenants.value.filter((item) => item.enabled === true || item.enabled === 1).length
  } else {
    // 租户身份看不到平台视角，不当作故障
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
    const list = trunkRes.value.data?.list ?? []
    lines.value = list.map((trunk) => {
      const stat = lineStats.get(trunk.name) || lineStats.get(trunk.lineNumber || '')
      return {
        ...trunk,
        todayTotal: stat?.total ?? 0,
        todayRate: stat ? stat.answerRate : null
      }
    })
    resources.value.trunk = trunkRes.value.data?.total ?? list.length
    resources.value.trunkEnabled = list.filter((item) => item.enabled).length
  } else {
    failed.push('线路')
  }

  resources.value.number = numberRes.status === 'fulfilled' ? numberRes.value.data?.total ?? 0 : 0
  resources.value.did = didRes.status === 'fulfilled' ? didRes.value.data?.total ?? 0 : 0
  resources.value.skill = skillRes.status === 'fulfilled' ? skillRes.value.data?.total ?? 0 : 0
  resources.value.outboundRunning = outboundRes.status === 'fulfilled' ? outboundRes.value.data?.total ?? 0 : 0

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

onMounted(() => {
  dashboardHero.onRefresh = load
  load()
  scheduleRefresh()
})

onBeforeUnmount(() => {
  window.clearInterval(timer)
  resetDashboardHero()
})
</script>

<template>
  <div class="xf-page">
    <a-spin :spinning="loading">
      <div class="stack">
      <div class="kpis">
        <div v-for="item in kpis" :key="item.key" class="xf-card kpi">
          <div class="kpi__label">{{ item.label }}</div>
          <div class="kpi__value">{{ item.value }}</div>
          <div class="kpi__sub">{{ item.sub }}</div>
        </div>
      </div>

      <div class="grid">
        <div class="main">
          <div class="xf-card">
            <div class="card__head">
              <h3 class="card__title">线路运行</h3>
              <span class="card__meta">启用 {{ resources.trunkEnabled }} / 共 {{ resources.trunk }} 条 · 今日 {{ lineCalls }} 通</span>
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
                <template v-else-if="column.key === 'todayRate'">{{ formatRate(record.todayRate) }}</template>
                <template v-else-if="column.key === 'enabled'">
                  <a-tag :color="record.enabled ? 'green' : 'default'">{{ record.enabled ? '启用' : '停用' }}</a-tag>
                </template>
              </template>
              <template #emptyText>
                <a-empty description="还没有配置中继线路" />
              </template>
            </a-table>

            <div class="line-foot">
              <div v-for="row in callMix" :key="row.label" class="foot-item">
                <span class="foot-item__label">{{ row.label }}</span>
                <span class="foot-item__value">{{ row.value }}</span>
              </div>
              <div class="foot-item">
                <span class="foot-item__label">接通</span>
                <span class="foot-item__value">{{ calls.answered }}</span>
              </div>
            </div>
          </div>

          <div class="xf-card">
            <div class="card__head">
              <h3 class="card__title">资源配置</h3>
              <span class="card__meta">号码池 · DID · 技能组 · 外呼任务</span>
            </div>
            <div class="resources">
              <div class="resource">
                <span class="resource__label">线路</span>
                <span class="resource__value">{{ resources.trunkEnabled }} / {{ resources.trunk }}</span>
              </div>
              <div class="resource">
                <span class="resource__label">号码</span>
                <span class="resource__value">{{ resources.number }}</span>
              </div>
              <div class="resource">
                <span class="resource__label">DID</span>
                <span class="resource__value">{{ resources.did }}</span>
              </div>
              <div class="resource">
                <span class="resource__label">技能组</span>
                <span class="resource__value">{{ resources.skill }}</span>
              </div>
              <div class="resource">
                <span class="resource__label">进行中任务</span>
                <span class="resource__value">{{ resources.outboundRunning }}</span>
              </div>
            </div>
          </div>
        </div>

        <div class="side">
          <div class="xf-card">
            <div class="card__head">
              <h3 class="card__title">坐席状态</h3>
              <span class="card__meta">在线 {{ seatSummary.online }} / {{ seatSummary.total }}</span>
            </div>
            <div class="seats">
              <div v-for="row in seatRows" :key="row.label" class="seat">
                <span class="seat__label">{{ row.label }}</span>
                <div class="seat__bar">
                  <div class="seat__fill" :class="`is-${row.tone}`" :style="{ width: `${(row.value / maxSeat) * 100}%` }" />
                </div>
                <span class="seat__value">{{ row.value }}</span>
              </div>
            </div>
          </div>

          <div class="xf-card">
            <div class="card__head">
              <h3 class="card__title">队列与实时会话</h3>
              <span class="card__meta">进行中 {{ live.sessions }}</span>
            </div>
            <div v-if="live.queues.length" class="queues">
              <div v-for="queue in live.queues" :key="queue.skillId" class="queue">
                <span class="queue__name">{{ queue.showName || queue.queueName }}</span>
                <span class="queue__meta">可用 {{ queue.available }} / 成员 {{ queue.members }}</span>
              </div>
            </div>
            <p v-else class="card__empty">暂无技能组队列</p>
          </div>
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

      <p v-if="warning" class="warn">{{ warning }}</p>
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

.warn {
  margin: 0;
  font-size: var(--xf-font-xs);
  color: var(--xf-warn);
}

@media (min-width: 1800px) {
  .grid {
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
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
}
</style>
