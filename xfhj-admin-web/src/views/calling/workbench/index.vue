<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { message } from 'ant-design-vue'
import { ReloadOutlined } from '@ant-design/icons-vue'
import {
  checkInSeat,
  checkOutSeat,
  fetchSeatBoard,
  resumeSeat,
  type WorkbenchBoard,
  type WorkbenchQueue,
  type WorkbenchSeat
} from '@/apis/seatWorkbench'
import { getErrorMessage } from '@/utils/error'
import { fetchLiveCalls, hangupCall, holdCall, unholdCall, type CallControlCall } from '@/apis/callControl'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import { useViewport } from '@/composables/useViewport'
import { SEAT_STATUS_COLOR } from '@/consts/status'


const { isMobile } = useViewport()
const loading = ref(false)
const actingId = ref<string | number | null>(null)
const board = ref<WorkbenchBoard>({ summary: emptySummary(), seats: [], queues: [] })
/** 通话中坐席的在途通话，按坐席 ID 缓存，用于区分"保持中"还是"通话中" */
const liveCalls = ref<Record<string, CallControlCall | undefined>>({})
let timer: number | undefined

const seatColumns = [
  { title: '工号', dataIndex: 'seatNo', width: 84 },
  { title: '姓名', dataIndex: 'name', width: 120 },
  { title: '分机', dataIndex: 'extension', width: 72 },
  { title: '状态', key: 'status', width: 84 },
  { title: '设备注册', key: 'device', width: 110 },
  { title: '技能组', key: 'queues', width: 120, ellipsis: true },
  { title: '今日通话', dataIndex: 'todayCalls' },
  { title: '已接听', dataIndex: 'todayAnswered' },
  { title: '接通率', key: 'todayAnswerRate' },
  { title: '通话时长', key: 'todayTalkSeconds' },
  { title: '操作', key: 'action', width: 190, fixed: 'right' as const }
]

const queueColumns = [
  { title: '技能组', dataIndex: 'showName' },
  { title: '物理队列', dataIndex: 'queueName' },
  { title: '成员', dataIndex: 'members' },
  { title: '可接听', dataIndex: 'available' },
  { title: '无停', dataIndex: 'paused' }
]

const summaryCards = computed(() => [
  { label: '坐席总数', value: board.value.summary.total, foot: '含离线' },
  { label: '已签入', value: board.value.summary.online, foot: '非离线状态' },
  { label: '设备在线', value: board.value.summary.devicesOnline, foot: '话机已注册' },
  { label: '空闲', value: board.value.summary.idle, foot: '可接听' },
  { label: '通话中', value: board.value.summary.busy, foot: '正在服务' },
  { label: '小休 / 话后', value: `${board.value.summary.rest} / ${board.value.summary.afterCall}`, foot: '无停接听' }
])

function emptySummary() {
  return { total: 0, online: 0, devicesOnline: 0, idle: 0, busy: 0, rest: 0, afterCall: 0 }
}

function formatSeconds(seconds?: number) {
  const total = Math.max(0, Math.round(seconds || 0))
  const hour = Math.floor(total / 3600)
  const minute = Math.floor((total % 3600) / 60)
  const second = String(total % 60).padStart(2, '0')
  return hour > 0 ? `${hour}:${minute.toString().padStart(2, '0')}:${second}` : `${minute}:${second}`
}

async function fetchBoard(showError = true) {
  loading.value = true
  try {
    const res = await fetchSeatBoard()
    board.value = {
      summary: res.data?.summary ?? emptySummary(),
      seats: res.data?.seats ?? [],
      queues: res.data?.queues ?? []
    }
    await refreshLiveCalls()
  } catch (e) {
    if (showError) message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

/** 只给通话中的坐席拉在途通话，数量通常很少，不做全表请求 */
async function refreshLiveCalls() {
  const busy = board.value.seats.filter((seat) => seat.status === 2)
  const entries = await Promise.all(
    busy.map(async (seat) => {
      try {
        const res = await fetchLiveCalls(seat.id)
        const calls = res.data ?? []
        const active = calls.find((item) => item.status === 'ANSWERED' || item.status === 'HOLD') ?? calls[0]
        return [String(seat.id), active] as const
      } catch {
        return [String(seat.id), undefined] as const
      }
    })
  )
  liveCalls.value = Object.fromEntries(entries)
}

/** 保持/恢复/挂断都先按坐席反查在途通话，呼入通话没有点击外呼会话 */
async function actCall(seat: WorkbenchSeat, action: 'hold' | 'unhold' | 'hangup') {
  actingId.value = seat.id
  try {
    const res = await fetchLiveCalls(seat.id)
    const active = (res.data ?? []).find((item) => item.status === 'ANSWERED' || item.status === 'HOLD')
    if (!active) {
      message.warning('该坐席当前没有可操作的桥接通话')
      return
    }
    if (action === 'hold') {
      await holdCall(active.callId)
    } else if (action === 'unhold') {
      await unholdCall(active.callId)
    } else {
      await hangupCall(active.callId)
    }
    message.success(action === 'hold' ? '已保持' : action === 'unhold' ? '已恢复通话' : '已挂断')
    await fetchBoard(false)
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    actingId.value = null
  }
}

async function act(seat: WorkbenchSeat, action: 'in' | 'out' | 'resume') {
  actingId.value = seat.id
  try {
    const call = action === 'in' ? checkInSeat : action === 'out' ? checkOutSeat : resumeSeat
    await call(seat.id)
    message.success(action === 'in' ? '已签入' : action === 'out' ? '已签出' : '已恢复空闲')
    await fetchBoard(false)
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    actingId.value = null
  }
}

function canCheckOut(seat: WorkbenchSeat) {
  return seat.status !== 0 && seat.status !== 2
}

onMounted(() => {
  fetchBoard()
  timer = window.setInterval(() => fetchBoard(false), 20000)
})

onBeforeUnmount(() => {
  if (timer) window.clearInterval(timer)
})
</script>

<template>
  <div class="workbench-page">
    <div class="stat-grid">
      <div v-for="card in summaryCards" :key="card.label" class="xf-card stat-card">
        <div class="stat-card__label">{{ card.label }}</div>
        <div class="stat-card__value">{{ card.value }}</div>
        <div class="stat-card__foot">{{ card.foot }}</div>
      </div>
    </div>

    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <div class="toolbar__title">坐席在岗与今日话务</div>
        <a-button :loading="loading" @click="fetchBoard()">
          <ReloadOutlined />
          刷新
        </a-button>
      </div>
      <div class="hint">每 20 秒自动刷新。签入要求坐席已启用并绑定分机；通话中不允许签出；小休或话后处理可恢复空闲。</div>

      <a-table
        v-if="!isMobile"
        :columns="seatColumns"
        :data-source="board.seats"
        :loading="loading"
        :pagination="false"
        row-key="id"
        size="small"
        :scroll="{ x: 1100 }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'status'">
            <a-tag :color="SEAT_STATUS_COLOR[record.status] ?? 'default'">{{ record.statusName }}</a-tag>
          </template>
          <template v-else-if="column.key === 'device'">
            <a-tag v-if="!record.extension" color="default">无分机</a-tag>
            <a-tag v-else-if="record.registered" color="green">已注册</a-tag>
            <a-tag v-else color="red">未注册</a-tag>
          </template>
          <template v-else-if="column.key === 'queues'">
            <span v-if="record.queues?.length">{{ record.queues.join('、') }}</span>
            <span v-else class="muted">未加入技能组</span>
          </template>
          <template v-else-if="column.key === 'todayAnswerRate'">{{ record.todayAnswerRate }}%</template>
          <template v-else-if="column.key === 'todayTalkSeconds'">{{ formatSeconds(record.todayTalkSeconds) }}</template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a-button
                v-if="record.status === 0"
                type="link"
                size="small"
                :disabled="!record.extension"
                :loading="actingId === record.id"
                @click="act(record, 'in')"
              >
                签入
              </a-button>
              <a-button
                v-if="record.status === 1"
                type="link"
                size="small"
                :loading="actingId === record.id"
                @click="act(record, 'out')"
              >
                签出
              </a-button>
              <a-button
                v-if="record.status === 3 || record.status === 4"
                type="link"
                size="small"
                :loading="actingId === record.id"
                @click="act(record, 'resume')"
              >
                恢复空闲
              </a-button>
              <a-button
                v-if="record.status === 3 || record.status === 4"
                type="link"
                size="small"
                danger
                @click="act(record, 'out')"
              >
                签出
              </a-button>
              <template v-if="record.status === 2">
                <a-button
                  type="link"
                  size="small"
                  :loading="actingId === record.id"
                  @click="actCall(record, liveCalls[String(record.id)]?.held ? 'unhold' : 'hold')"
                >
                  {{ liveCalls[String(record.id)]?.held ? '恢复' : '保持' }}
                </a-button>
                <a-button
                  type="link"
                  size="small"
                  danger
                  :loading="actingId === record.id"
                  @click="actCall(record, 'hangup')"
                >
                  挂断
                </a-button>
              </template>
            </a-space>
          </template>
        </template>
      </a-table>

      <MobileCardList v-else :items="board.seats" :loading="loading" empty-description="还没有坐席">
        <template #item="{ item }">
          <div class="seat-card">
            <div class="seat-card__head">
              <div class="seat-card__title">{{ item.name }} · {{ item.seatNo }}</div>
              <a-tag :color="SEAT_STATUS_COLOR[item.status] ?? 'default'">{{ item.statusName }}</a-tag>
            </div>
            <div class="seat-card__meta">分机 {{ item.extension || '未绑定' }}</div>
            <div class="seat-card__meta">技能组：{{ item.queues?.length ? item.queues.join('、') : '未加入' }}</div>
            <div class="seat-card__meta">
              今日 {{ item.todayCalls }} 通 / 接听 {{ item.todayAnswered }} / {{ item.todayAnswerRate }}% / {{ formatSeconds(item.todayTalkSeconds) }}
            </div>
            <div class="seat-card__actions">
              <a-button
                v-if="item.status === 0"
                size="small"
                type="primary"
                :disabled="!item.extension"
                :loading="actingId === item.id"
                @click="act(item, 'in')"
              >
                签入
              </a-button>
              <a-button
                v-if="canCheckOut(item)"
                size="small"
                :loading="actingId === item.id"
                @click="act(item, 'out')"
              >
                签出
              </a-button>
              <a-button
                v-if="item.status === 3 || item.status === 4"
                size="small"
                :loading="actingId === item.id"
                @click="act(item, 'resume')"
              >
                恢复空闲
              </a-button>
              <template v-if="item.status === 2">
                <a-button
                  size="small"
                  :loading="actingId === item.id"
                  @click="actCall(item, liveCalls[String(item.id)]?.held ? 'unhold' : 'hold')"
                >
                  {{ liveCalls[String(item.id)]?.held ? '恢复' : '保持' }}
                </a-button>
                <a-button
                  size="small"
                  danger
                  :loading="actingId === item.id"
                  @click="actCall(item, 'hangup')"
                >
                  挂断
                </a-button>
              </template>
            </div>
          </div>
        </template>
      </MobileCardList>
    </div>

    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <div class="toolbar__title">技能组队列</div>
        <span class="muted">成员与无停状态来自 Asterisk realtime 的 queue_members</span>
      </div>
      <a-table
        v-if="!isMobile"
        :columns="queueColumns"
        :data-source="board.queues"
        :pagination="false"
        row-key="queueName"
        size="small"
        :scroll="{ x: 700 }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'available'">
            <a-tag :color="record.available > 0 ? 'green' : 'red'">{{ record.available }}</a-tag>
          </template>
        </template>
      </a-table>
      <div v-else class="queue-list">
        <EmptyState v-if="!board.queues.length" description="没没有技能组队列" />
        <div v-for="row in board.queues" :key="row.queueName" class="queue-card">
          <div class="seat-card__head">
            <div class="seat-card__title">{{ row.showName }}</div>
            <a-tag :color="row.available > 0 ? 'green' : 'red'">可接听 {{ row.available }}</a-tag>
          </div>
          <div class="seat-card__meta">{{ row.queueName }}</div>
          <div class="seat-card__meta">成员 {{ row.members }} / 无停 {{ row.paused }}</div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped lang="less">
.workbench-page {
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
  padding: var(--xf-gap-md);
}

.stat-card__label {
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
}

.stat-card__value {
  margin: var(--xf-gap-xs) 0 var(--xf-gap-hair);
  font-size: var(--xf-font-xl);
  font-weight: 600;
}

.stat-card__foot {
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap);
  flex-wrap: wrap;
}

.toolbar__title {
  font-weight: 600;
}

.hint {
  margin-bottom: var(--xf-gap);
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
}

.muted {
  color: var(--xf-text-2);
}

.seat-card {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  font-size: var(--xf-font-sm);
}

.seat-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
}

.seat-card__title {
  font-weight: 600;
}

.seat-card__meta {
  color: var(--xf-text-2);
}

.seat-card__actions {
  display: flex;
  gap: var(--xf-gap-xs);
  margin-top: var(--xf-gap-xs);
}

.queue-list {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap);
}

.queue-card {
  padding: var(--xf-gap-md);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
}
</style>
