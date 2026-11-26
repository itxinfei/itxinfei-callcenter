<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { message, Modal } from 'ant-design-vue'
import { ReloadOutlined } from '@ant-design/icons-vue'
import {
  fetchRealtimeMonitor,
  hangupRealtimeSession,
  type RealtimeMonitor,
  type RealtimeSession
} from '@/apis/monitor'
import type { WorkbenchSeat } from '@/apis/seatWorkbench'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import { useViewport } from '@/composables/useViewport'

const STATUS_COLOR: Record<number, string> = {
  0: 'default',
  1: 'green',
  2: 'blue',
  3: 'orange',
  4: 'purple'
}

const PHASE_LABELS: Record<string, string> = {
  CONVERSING: '对话中',
  TRANSFERRING: '转人工中',
  HANGUP: '挂机中',
  TERMINATED: '已结束'
}

const { isMobile } = useViewport()
const loading = ref(false)
const snapshot = ref<RealtimeMonitor>(emptySnapshot())
const actingChannel = ref<string | null>(null)
let timer: number | undefined

const sessionColumns = [
  { title: '通道', dataIndex: 'channel', width: 210, ellipsis: true },
  { title: '智能体', key: 'agentId', width: 110 },
  { title: '模型', dataIndex: 'model', width: 190, ellipsis: true },
  { title: '阶段', key: 'phase', width: 95 },
  { title: '开始', dataIndex: 'startedAt', width: 90 },
  { title: '已持续', key: 'durationSeconds', width: 90 },
  { title: '用户最后一句话', dataIndex: 'lastUserText', ellipsis: true },
  { title: '操作', key: 'action', width: 80, fixed: 'right' as const }
]

const seatColumns = [
  { title: '工号', dataIndex: 'seatNo', width: 105 },
  { title: '姓名', dataIndex: 'name', width: 110 },
  { title: '分机', dataIndex: 'extension', width: 90 },
  { title: '状态', key: 'status', width: 95 },
  { title: '技能组', key: 'queues', width: 160, ellipsis: true },
  { title: '今日通话', dataIndex: 'todayCalls', width: 95 },
  { title: '接通率', key: 'todayAnswerRate', width: 90 }
]

const queueColumns = [
  { title: '技能组', dataIndex: 'showName', width: 150 },
  { title: '物理队列', dataIndex: 'queueName', width: 180 },
  { title: '成员', dataIndex: 'members', width: 80 },
  { title: '可接听', dataIndex: 'available', width: 85 },
  { title: '暂停', dataIndex: 'paused', width: 80 }
]

const availableTotal = computed(() =>
  snapshot.value.queues.reduce((sum, queue) => sum + (queue.available || 0), 0)
)

const summaryCards = computed(() => [
  { label: '在线坐席', value: snapshot.value.summary.online, foot: `总数 ${snapshot.value.summary.total}` },
  { label: '空闲', value: snapshot.value.summary.idle, foot: '可接听' },
  { label: '通话中', value: snapshot.value.summary.busy, foot: '坐席占用' },
  { label: 'AI 实时会话', value: snapshot.value.sessionCount, foot: '进程内在途' },
  { label: '队列可接听', value: availableTotal.value, foot: '全部技能组合计' }
])

function emptySummary() {
  return { total: 0, online: 0, idle: 0, busy: 0, rest: 0, afterCall: 0 }
}

function emptySnapshot(): RealtimeMonitor {
  return {
    generatedAt: '',
    summary: emptySummary(),
    seats: [],
    queues: [],
    sessions: [],
    sessionCount: 0
  }
}

function formatSeconds(seconds?: number) {
  const total = Math.max(0, Math.round(seconds || 0))
  const hour = Math.floor(total / 3600)
  const minute = Math.floor((total % 3600) / 60)
  const second = String(total % 60).padStart(2, '0')
  return hour > 0 ? `${hour}:${minute.toString().padStart(2, '0')}:${second}` : `${minute}:${second}`
}

function phaseLabel(value?: string) {
  if (!value) return '—'
  return PHASE_LABELS[value] ?? value
}

async function fetchSnapshot(showError = true) {
  loading.value = true
  try {
    const res = await fetchRealtimeMonitor()
    const data = res.data
    snapshot.value = data
      ? {
          ...data,
          summary: data.summary ?? emptySummary(),
          seats: data.seats ?? [],
          queues: data.queues ?? [],
          sessions: data.sessions ?? [],
          sessionCount: data.sessionCount ?? 0
        }
      : emptySnapshot()
  } catch (e) {
    if (showError) message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

function seatQueues(seat: WorkbenchSeat) {
  return seat.queues?.length ? seat.queues.join('、') : '未加入'
}

function hangup(row: RealtimeSession) {
  Modal.confirm({
    title: '强制挂断会话',
    content: `确认挂断通道 ${row.channel}？AI 会立即停止对话并释放通话。`,
    okText: '挂断',
    okType: 'danger',
    async onOk() {
      actingChannel.value = row.channel
      try {
        const res = await hangupRealtimeSession(row.channel)
        if (res.data === false) {
          message.warning('会话已结束或不存在，刷新即可')
        } else {
          message.success('已触发挂断')
        }
        await fetchSnapshot(false)
      } catch (e) {
        message.error(getErrorMessage(e))
      } finally {
        actingChannel.value = null
      }
    }
  })
}

onMounted(() => {
  fetchSnapshot()
  timer = window.setInterval(() => fetchSnapshot(false), 10000)
})

onBeforeUnmount(() => {
  if (timer) window.clearInterval(timer)
})
</script>

<template>
  <div class="monitor-page">
    <div class="stat-grid">
      <div v-for="card in summaryCards" :key="card.label" class="xf-card stat-card">
        <div class="stat-card__label">{{ card.label }}</div>
        <div class="stat-card__value">{{ card.value }}</div>
        <div class="stat-card__foot">{{ card.foot }}</div>
      </div>
    </div>

    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <div>
          <div class="toolbar__title">AI 实时会话</div>
          <div class="muted">快照时间 {{ snapshot.generatedAt || '—' }} · 每 10 秒轮询</div>
        </div>
        <a-button :loading="loading" @click="fetchSnapshot()">
          <ReloadOutlined />
          刷新
        </a-button>
      </div>

      <a-table
        v-if="!isMobile"
        :columns="sessionColumns"
        :data-source="snapshot.sessions"
        :loading="loading"
        :pagination="false"
        row-key="channel"
        size="middle"
        :scroll="{ x: 980 }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'agentId'">{{ record.agentId || '—' }}</template>
          <template v-else-if="column.key === 'phase'">
            <a-tag color="blue">{{ phaseLabel(record.phase) }}</a-tag>
          </template>
          <template v-else-if="column.key === 'durationSeconds'">{{ formatSeconds(record.durationSeconds) }}</template>
          <template v-else-if="column.key === 'action'">
            <a
              class="danger-link"
              :class="{ disabled: actingChannel === record.channel }"
              @click="actingChannel ? undefined : hangup(record)"
            >
              挂断
            </a>
          </template>
        </template>
        <template #emptyText>
          <EmptyState description="当前没有 AI 实时会话；来电接通后会在这里出现" />
        </template>
      </a-table>

      <MobileCardList
        v-else
        :items="snapshot.sessions"
        :loading="loading"
        empty-description="当前没有 AI 实时会话"
      >
        <template #item="{ item }">
          <div class="mono-card">
            <div class="mono-card__head">
              <div class="mono-card__title">智能体 {{ item.agentId || '—' }}</div>
              <a-tag color="blue">{{ phaseLabel(item.phase) }}</a-tag>
            </div>
            <div class="mono-card__meta">{{ item.model || '未知模型' }}</div>
            <div class="mono-card__meta">通道 {{ item.channel }}</div>
            <div class="mono-card__meta">
              开始 {{ item.startedAt || '—' }} · 已持续 {{ formatSeconds(item.durationSeconds) }}
            </div>
            <div class="mono-card__text">{{ item.lastUserText || '用户尚未说话' }}</div>
            <div class="mono-card__actions">
              <a-button size="small" danger :loading="actingChannel === item.channel" @click="hangup(item)">
                挂断
              </a-button>
            </div>
          </div>
        </template>
      </MobileCardList>
    </div>

    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <div class="toolbar__title">坐席在岗</div>
        <span class="muted">状态来自库内坐席表，话务量为今日口径</span>
      </div>
      <a-table
        v-if="!isMobile"
        :columns="seatColumns"
        :data-source="snapshot.seats"
        :pagination="false"
        row-key="id"
        size="middle"
        :scroll="{ x: 900 }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'status'">
            <a-tag :color="STATUS_COLOR[record.status] ?? 'default'">{{ record.statusName }}</a-tag>
          </template>
          <template v-else-if="column.key === 'queues'">
            <span :class="{ muted: !record.queues?.length }">{{ seatQueues(record) }}</span>
          </template>
          <template v-else-if="column.key === 'todayAnswerRate'">{{ record.todayAnswerRate }}%</template>
        </template>
        <template #emptyText>
          <EmptyState description="还没有坐席" />
        </template>
      </a-table>
      <MobileCardList v-else :items="snapshot.seats" empty-description="还没有坐席">
        <template #item="{ item }">
          <div class="mono-card">
            <div class="mono-card__head">
              <div class="mono-card__title">{{ item.name }} · {{ item.seatNo }}</div>
              <a-tag :color="STATUS_COLOR[item.status] ?? 'default'">{{ item.statusName }}</a-tag>
            </div>
            <div class="mono-card__meta">分机 {{ item.extension || '未绑定' }} · {{ seatQueues(item) }}</div>
            <div class="mono-card__meta">
              今日 {{ item.todayCalls }} 通 · 接通率 {{ item.todayAnswerRate }}%
            </div>
          </div>
        </template>
      </MobileCardList>
    </div>

    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <div class="toolbar__title">技能组队列</div>
        <span class="muted">成员与暂停来自 queue_members</span>
      </div>
      <a-table
        v-if="!isMobile"
        :columns="queueColumns"
        :data-source="snapshot.queues"
        :pagination="false"
        row-key="queueName"
        size="middle"
        :scroll="{ x: 700 }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'available'">
            <a-tag :color="record.available > 0 ? 'green' : 'red'">{{ record.available }}</a-tag>
          </template>
        </template>
        <template #emptyText>
          <EmptyState description="还没有技能组队列" />
        </template>
      </a-table>
      <MobileCardList v-else :items="snapshot.queues" empty-description="还没有技能组队列">
        <template #item="{ item }">
          <div class="mono-card">
            <div class="mono-card__head">
              <div class="mono-card__title">{{ item.showName }}</div>
              <a-tag :color="item.available > 0 ? 'green' : 'red'">可接听 {{ item.available }}</a-tag>
            </div>
            <div class="mono-card__meta">{{ item.queueName }}</div>
            <div class="mono-card__meta">成员 {{ item.members }} / 暂停 {{ item.paused }}</div>
          </div>
        </template>
      </MobileCardList>
    </div>
  </div>
</template>

<style scoped lang="less">
.monitor-page {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-md);
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
  gap: var(--xf-gap);
}

.stat-card {
  padding: 16px;
}

.stat-card__label {
  color: var(--xf-text-secondary);
  font-size: 12px;
}

.stat-card__value {
  margin: 6px 0 2px;
  font-size: 24px;
  font-weight: 600;
}

.stat-card__foot {
  color: var(--xf-text-secondary);
  font-size: 12px;
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--xf-gap);
  margin-bottom: 12px;
  flex-wrap: wrap;
}

.toolbar__title {
  font-weight: 600;
}

.muted {
  color: var(--xf-text-secondary);
  font-size: 12px;
}

.mono-card {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  font-size: 13px;
}

.mono-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
}

.mono-card__title {
  font-weight: 600;
}

.mono-card__meta {
  color: var(--xf-text-secondary);
}

.mono-card__text {
  margin-top: 4px;
  padding: 6px 8px;
  border-radius: var(--xf-radius-sm);
  background: var(--xf-bg);
  color: var(--xf-text-2);
}

.danger-link {
  color: var(--xf-danger);
}

.danger-link.disabled {
  color: var(--xf-text-3);
  cursor: not-allowed;
}

.mono-card__actions {
  margin-top: 8px;
}
</style>
