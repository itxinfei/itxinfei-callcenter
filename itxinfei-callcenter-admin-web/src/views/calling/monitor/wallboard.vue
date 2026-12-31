<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import EmptyState from '@/components/EmptyState.vue'
import { fetchWallboard, type Wallboard } from '@/apis/monitor'
import { SEAT_STATUS_COLOR, xfTagType } from '@/consts/status'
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
        <el-button :loading="loading" @click="load()">刷新</el-button>
      </div>
    </div>

    <div v-if="loading && !board" class="wallboard__loading">
      <div class="xf-spin" ></div>
    </div>

    <EmptyState
 v-else-if="loadError"
 description="实时数据暂时取不到，稍后重试"
    >
      <template #action>
        <el-button type="primary" @click="load()">重新加载</el-button>
      </template>
    </EmptyState>

    <template v-else-if="board">
      <section class="wb-kpis" aria-label="关键指标">
        <div v-for="item in kpis" :key="item.label" class="xf-card wb-kpi">
          <span class="wb-kpi__label">{{ item.label }}</span>
          <span class="wb-kpi__figure">
            <span class="kpi__value wb-kpi__value">{{ item.value }}</span>
            <span v-if="item.unit" class="wb-kpi__unit">{{ item.unit }}</span>
          </span>
        </div>
      </section>

      <section class="xf-card wallboard__card">
        <div class="wallboard__card-head">
          <h3 class="wallboard__card-title">坐席状态墙</h3>
          <span class="wallboard__hint">在岗 {{ board.summary?.online ?? 0 }} / 共 {{ board.seats.length }} 人</span>
        </div>
        <el-table :data="seatRows" size="small" row-key="id" class="xf-table-scroll xf-table-scroll--x640">
<el-table-column prop="seatNo" label="工号" width="90">
        </el-table-column>
        <el-table-column prop="name" label="姓名" width="100">
        </el-table-column>
        <el-table-column prop="extension" label="分机" width="80">
        </el-table-column>
        <el-table-column prop="statusName" label="状态" width="90">
        <template #default="{ row }">
        <el-tag :type="xfTagType(SEAT_STATUS_COLOR[row.status])">{{ row.statusName || '—' }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column prop="queues" label="技能组" show-overflow-tooltip>
        <template #default="{ row }">
        <el-tooltip v-if="row.queues && row.queues.length" :content="row.queues.join('、')">
        <span>{{ row.queues.join('、') }}</span>
        </el-tooltip>
        <span v-else>—</span>
        </template>
        </el-table-column>
        <el-table-column prop="todayCalls" label="今日通话" width="100" align="right">
        <template #default="{ row }">
        {{ row.todayCalls ?? 0 }}
        </template>
        </el-table-column>
        <el-table-column prop="todayAnswerRate" label="接通率" width="90" align="right">
        <template #default="{ row }">
        {{ percent(row.todayAnswerRate) }}
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState compact description="还没有坐席签入，签入后这里显示状态墙" />
        </template>
      </el-table>
      </section>

      <section class="xf-card wallboard__card">
        <div class="wallboard__card-head">
          <h3 class="wallboard__card-title">技能组队列</h3>
          <span class="wallboard__hint">
            今日进线 {{ board.today?.queueJoins ?? 0 }} 通 · 服务水平 {{ percent(board.today?.serviceLevel) }}
            <template v-if="!board.today?.collected"> · 实时排队未采集（需在 Asterisk 侧开启）</template>
          </span>
        </div>
        <el-table :data="board.queues" size="small" row-key="queueName" class="xf-table-scroll xf-table-scroll--x940">
<el-table-column prop="showName" label="队列" show-overflow-tooltip>
        <template #default="{ row }">
        {{ row.showName || row.queueName }}
        </template>
        </el-table-column>
        <el-table-column prop="members" label="成员" width="70" align="right">
        </el-table-column>
        <el-table-column prop="available" label="可接听" width="80" align="right">
        </el-table-column>
        <el-table-column prop="waiting" label="当前排队" width="90" align="right">
        <template #default="{ row }">
        {{ row.waiting === null || row.waiting === undefined ? '—' : row.waiting }}
        </template>
        </el-table-column>
        <el-table-column prop="longestWaitSeconds" label="最长等待" width="100" align="right">
        <template #default="{ row }">
        {{ row.longestWaitSeconds === null || row.longestWaitSeconds === undefined ? '—' : waitSeconds(row.longestWaitSeconds) }}
        </template>
        </el-table-column>
        <el-table-column prop="total" label="今日进线" width="90" align="right">
        </el-table-column>
        <el-table-column prop="answered" label="接通" width="80" align="right">
        </el-table-column>
        <el-table-column prop="abandoned" label="放弃" width="80" align="right">
        </el-table-column>
        <el-table-column prop="answerRate" label="接通率" width="90" align="right">
        <template #default="{ row }">
        {{ percent(row.answerRate) }}
        </template>
        </el-table-column>
        <el-table-column prop="avgWaitSeconds" label="平均等待" width="100" align="right">
        <template #default="{ row }">
        {{ waitSeconds(row.avgWaitSeconds) }}
        </template>
        </el-table-column>
        <el-table-column prop="serviceLevel" label="服务水平" width="90" align="right">
        <template #default="{ row }">
        {{ percent(row.serviceLevel) }}
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState compact description="还没有技能组，或今日暂无进线" />
        </template>
      </el-table>
      </section>

      <section v-if="board.sessions.length" class="xf-card wallboard__card">
        <div class="wallboard__card-head">
          <h3 class="wallboard__card-title">进行中的 AI 会话</h3>
          <span class="wallboard__hint">{{ board.sessionCount }} 通</span>
        </div>
        <el-table :data="board.sessions" size="small" row-key="channel" class="xf-table-scroll xf-table-scroll--x640">
<el-table-column prop="channel" label="通道" show-overflow-tooltip>
        </el-table-column>
        <el-table-column prop="phase" label="阶段" width="110">
        <template #default="{ row }">
        {{ phaseLabel(row.phase) }}
        </template>
        </el-table-column>
        <el-table-column prop="durationSeconds" label="已持续" width="100" align="right">
        <template #default="{ row }">
        {{ formatDuration(row.durationSeconds) }}
        </template>
        </el-table-column>
        <el-table-column prop="lastUserText" label="用户最后一句话" show-overflow-tooltip>
        <template #default="{ row }">
        <el-tooltip v-if="row.lastUserText" content="row.lastUserText">
        <span>{{ row.lastUserText || '—' }}</span>
        </el-tooltip>
        <span v-else>—</span>
        </template>
        </el-table-column>
      </el-table>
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
/* 13 张指标卡：flex-basis 0 时永远挤在一行，宽度被压到 90 以内、标签和数值全换行溢出，
   改自适应栅格后按 124 起排，一行放不下的自动落到第二行 */
.wb-kpis {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(124px, 1fr));
  gap: var(--xf-gap);
}

.wb-kpi {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
}

.wb-kpi__label {
  overflow: hidden;
  font-size: var(--xf-font-sm);
  color: var(--xf-text-3);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.wb-kpi__figure {
  display: flex;
  align-items: baseline;
  gap: var(--xf-gap-2xs);
  min-width: 0;
}

.wb-kpi__value {
  font-size: var(--xf-font-2xl);
  line-height: 1.2;
  font-weight: 600;
  color: var(--xf-text-1);
  white-space: nowrap;
}

.wb-kpi__unit {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-3);
  white-space: nowrap;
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
