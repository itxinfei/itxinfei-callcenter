<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { message } from 'ant-design-vue'
import EmptyState from '@/components/EmptyState.vue'
import { fetchWallboard, type Wallboard } from '@/apis/monitor'
import { SEAT_STATUS_COLOR } from '@/consts/status'
import { phaseLabel } from '@/consts/realtime'
import { getErrorMessage } from '@/utils/error'

/** 只读大屏：15 秒轮询，与后台「实时监控」同口径，另加今日排队/接通指标 */
const REFRESH_MS = 15000

const loading = ref(false)
const loadError = ref('')
const board = ref<Wallboard | null>(null)
let timer: number | undefined

async function load(silent = false) {
  if (!silent) loading.value = true
  try {
    const res = await fetchWallboard()
    board.value = res.data ?? null
    loadError.value = ''
  } catch (e) {
    const msg = getErrorMessage(e)
    // 已有数据时后台刷新失败只提示，不清空画面；首次失败给可重试的错误态
    if (board.value) message.warning(msg)
    else loadError.value = msg || '实时数据暂时取不到，稍后重试'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  load()
  timer = window.setInterval(() => load(true), REFRESH_MS)
})
onBeforeUnmount(() => {
  if (timer) window.clearInterval(timer)
})

const kpis = computed(() => {
  const b = board.value
  if (!b) return []
  const s = b.summary ?? {}
  const t = b.today ?? {}
  return [
    { label: '在岗坐席', value: s.online ?? 0, unit: '人' },
    { label: '空闲', value: s.idle ?? 0, unit: '人' },
    { label: '通话中', value: s.busy ?? 0, unit: '人' },
    { label: '小休', value: s.rest ?? 0, unit: '人' },
    { label: '话后处理', value: s.afterCall ?? 0, unit: '人' },
    { label: 'AI 会话', value: b.sessionCount ?? 0, unit: '通' },
    // 实时排队来自 AMI QueueStatus；未采集（开关关/未连 Asterisk）时显示「—」，不拿今日累计冒充
    {
      label: '当前排队',
      value: t.collected ? (t.totalWaiting ?? 0) : '—',
      unit: t.collected ? '人' : ''
    },
    {
      label: '最长等待',
      value: t.collected ? waitSeconds(t.longestWaitSeconds) : '—',
      unit: ''
    },
    { label: '今日进线', value: t.queueJoins ?? 0, unit: '通' },
    { label: '接通率', value: percent(t.answerRate), unit: '' },
    { label: '放弃率', value: percent(t.abandonRate), unit: '' },
    { label: '平均等待', value: waitSeconds(t.avgWaitSeconds), unit: '' },
    { label: '服务水平', value: percent(t.serviceLevel), unit: '' }
  ]
})

/** 坐席按状态排序：通话中最值得关注，其次空闲、小休/话后，离线沉底 */
const seatRows = computed(() => {
  const rows = [...(board.value?.seats ?? [])]
  const weight = (status?: number) => ({ 2: 0, 1: 1, 3: 2, 4: 2, 0: 3 }[status ?? 0] ?? 4)
  return rows.sort((a, b) => weight(a.status) - weight(b.status))
})

function percent(value?: number | null) {
  return value === undefined || value === null ? '—' : `${Number(value).toFixed(1)}%`
}

function waitSeconds(value?: number | null) {
  return value === undefined || value === null ? '—' : `${Math.round(value)} s`
}

function formatDuration(total = 0) {
  const s = Math.max(0, Math.floor(total))
  const h = Math.floor(s / 3600)
  const m = Math.floor((s % 3600) / 60)
  const sec = s % 60
  return h > 0
    ? `${h}:${String(m).padStart(2, '0')}:${String(sec).padStart(2, '0')}`
    : `${m}:${String(sec).padStart(2, '0')}`
}

const seatColumns = [
  { title: '工号', dataIndex: 'seatNo', width: 90 },
  { title: '姓名', dataIndex: 'name', width: 100 },
  { title: '分机', dataIndex: 'extension', width: 80 },
  { title: '状态', dataIndex: 'statusName', width: 90 },
  { title: '技能组', dataIndex: 'queues', ellipsis: true },
  { title: '今日通话', dataIndex: 'todayCalls', width: 100, align: 'right' },
  { title: '接通率', dataIndex: 'todayAnswerRate', width: 90, align: 'right' }
]

const queueColumns = [
  { title: '队列', dataIndex: 'showName', ellipsis: true },
  { title: '成员', dataIndex: 'members', width: 70, align: 'right' },
  { title: '可接听', dataIndex: 'available', width: 80, align: 'right' },
  { title: '当前排队', dataIndex: 'waiting', width: 90, align: 'right' },
  { title: '最长等待', dataIndex: 'longestWaitSeconds', width: 100, align: 'right' },
  { title: '今日进线', dataIndex: 'total', width: 90, align: 'right' },
  { title: '接通', dataIndex: 'answered', width: 80, align: 'right' },
  { title: '放弃', dataIndex: 'abandoned', width: 80, align: 'right' },
  { title: '接通率', dataIndex: 'answerRate', width: 90, align: 'right' },
  { title: '平均等待', dataIndex: 'avgWaitSeconds', width: 100, align: 'right' },
  { title: '服务水平', dataIndex: 'serviceLevel', width: 90, align: 'right' }
]

const sessionColumns = [
  { title: '通道', dataIndex: 'channel', ellipsis: true },
  { title: '阶段', dataIndex: 'phase', width: 110 },
  { title: '已持续', dataIndex: 'durationSeconds', width: 100, align: 'right' },
  { title: '用户最后一句话', dataIndex: 'lastUserText', ellipsis: true }
]
</script>

<template>
  <div class="xf-page wallboard">
    <div class="xf-toolbar wallboard__bar">
      <div class="wallboard__title">
        <p class="xf-page__desc">
          坐席状态墙与今日话务，每 15 秒自动刷新 · 生成于 {{ board?.generatedAt ?? '—' }}
        </p>
      </div>
      <div class="wallboard__actions">
        <RouterLink to="/calling/monitor" class="wallboard__link">实时监控</RouterLink>
        <a-button :loading="loading" @click="load()">刷新</a-button>
      </div>
    </div>

    <div v-if="loading && !board" class="wallboard__loading">
      <a-spin size="large" />
    </div>

    <EmptyState
      v-else-if="loadError"
      description="实时数据暂时取不到，稍后重试"
    >
      <template #action>
        <a-button type="primary" @click="load()">重新加载</a-button>
      </template>
    </EmptyState>

    <template v-else-if="board">
      <section class="wb-kpis" aria-label="关键指标">
        <div v-for="item in kpis" :key="item.label" class="xf-card wb-kpi">
          <span class="wb-kpi__label">{{ item.label }}</span>
          <span class="kpi__value wb-kpi__value">{{ item.value }}</span>
          <span v-if="item.unit" class="wb-kpi__unit">{{ item.unit }}</span>
        </div>
      </section>

      <section class="xf-card wallboard__card">
        <div class="wallboard__card-head">
          <h3 class="wallboard__card-title">坐席状态墙</h3>
          <span class="wallboard__hint">在岗 {{ board.summary?.online ?? 0 }} / 共 {{ board.seats.length }} 人</span>
        </div>
        <a-table
          :columns="seatColumns"
          :data-source="seatRows"
          :pagination="false"
          :scroll="{ x: 640 }"
          size="small"
          row-key="id"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.dataIndex === 'statusName'">
              <a-tag :color="SEAT_STATUS_COLOR[record.status]">{{ record.statusName || '—' }}</a-tag>
            </template>
            <template v-else-if="column.dataIndex === 'queues'">
              <a-tooltip v-if="record.queues && record.queues.length" :title="record.queues.join('、')">
                <span>{{ record.queues.join('、') }}</span>
              </a-tooltip>
              <span v-else>—</span>
            </template>
            <template v-else-if="column.dataIndex === 'todayAnswerRate'">{{ percent(record.todayAnswerRate) }}</template>
            <template v-else-if="column.dataIndex === 'todayCalls'">{{ record.todayCalls ?? 0 }}</template>
          </template>
          <template #emptyText>
            <EmptyState compact description="还没有坐席签入，签入后这里显示状态墙" />
          </template>
        </a-table>
      </section>

      <section class="xf-card wallboard__card">
        <div class="wallboard__card-head">
          <h3 class="wallboard__card-title">技能组队列</h3>
          <span class="wallboard__hint">
            今日进线 {{ board.today?.queueJoins ?? 0 }} 通 · 服务水平 {{ percent(board.today?.serviceLevel) }}
            <template v-if="!board.today?.collected"> · 实时排队未采集（需在 Asterisk 侧开启）</template>
          </span>
        </div>
        <a-table
          :columns="queueColumns"
          :data-source="board.queues"
          :pagination="false"
          :scroll="{ x: 940 }"
          size="small"
          row-key="queueName"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.dataIndex === 'showName'">{{ record.showName || record.queueName }}</template>
            <template v-else-if="column.dataIndex === 'waiting'">
              {{ record.waiting === null || record.waiting === undefined ? '—' : record.waiting }}
            </template>
            <template v-else-if="column.dataIndex === 'longestWaitSeconds'">
              {{ record.longestWaitSeconds === null || record.longestWaitSeconds === undefined ? '—' : waitSeconds(record.longestWaitSeconds) }}
            </template>
            <template v-else-if="column.dataIndex === 'answerRate'">{{ percent(record.answerRate) }}</template>
            <template v-else-if="column.dataIndex === 'avgWaitSeconds'">{{ waitSeconds(record.avgWaitSeconds) }}</template>
            <template v-else-if="column.dataIndex === 'serviceLevel'">{{ percent(record.serviceLevel) }}</template>
          </template>
          <template #emptyText>
            <EmptyState compact description="还没有技能组，或今日暂无进线" />
          </template>
        </a-table>
      </section>

      <section v-if="board.sessions.length" class="xf-card wallboard__card">
        <div class="wallboard__card-head">
          <h3 class="wallboard__card-title">进行中的 AI 会话</h3>
          <span class="wallboard__hint">{{ board.sessionCount }} 通</span>
        </div>
        <a-table
          :columns="sessionColumns"
          :data-source="board.sessions"
          :pagination="false"
          :scroll="{ x: 640 }"
          size="small"
          row-key="channel"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.dataIndex === 'phase'">{{ phaseLabel(record.phase) }}</template>
            <template v-else-if="column.dataIndex === 'durationSeconds'">{{ formatDuration(record.durationSeconds) }}</template>
            <template v-else-if="column.dataIndex === 'lastUserText'">
              <a-tooltip v-if="record.lastUserText" :title="record.lastUserText">
                <span>{{ record.lastUserText || '—' }}</span>
              </a-tooltip>
              <span v-else>—</span>
            </template>
          </template>
        </a-table>
      </section>
    </template>
  </div>
</template>

<style scoped lang="less">
.wallboard__bar {
  flex-wrap: wrap;
}

.wallboard__title {
  min-width: 0;
}

.wallboard__actions {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
}

.wallboard__link {
  color: var(--xf-primary);
}

.wallboard__loading {
  display: grid;
  place-items: center;
  padding: var(--xf-gap-2xl) 0;
}

/* KPI 行：等宽自适应、窄屏换行，不写死最小宽度（防溢出） */
.wb-kpis {
  display: flex;
  flex-wrap: wrap;
  gap: var(--xf-gap);
}

.wb-kpi {
  flex: 1 1 0;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
}

.wb-kpi__label {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-3);
}

.wb-kpi__value {
  font-size: var(--xf-font-2xl);
  line-height: 1.2;
  font-weight: 600;
  color: var(--xf-text-1);
}

.wb-kpi__unit {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-3);
}

.wallboard__card {
  margin-top: var(--xf-gap);
}

.wallboard__card-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap);
}

.wallboard__card-title {
  margin: 0;
  font-size: var(--xf-font-lg);
  font-weight: 600;
  color: var(--xf-text-1);
}

.wallboard__hint {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-3);
}
</style>
