<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { ReloadOutlined } from '@ant-design/icons-vue'
import {
  fetchRealtimeMonitor,
  hangupRealtimeSession,
  type RealtimeMonitor,
  type RealtimeSession
} from '@/apis/monitor'
import { fetchLiveCalls, monitorCall, applyMonitorTicket, streamCallEvents, hangupCall, type CallControlCall } from '@/apis/callControl'
import type { WorkbenchSeat } from '@/apis/seatWorkbench'
import { getErrorMessage } from '@/utils/error'
import { getUser, isTenantScope } from '@/utils/auth'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import { useViewport } from '@/composables/useViewport'
import { XF_STATUS_COLOR, SEAT_STATUS_COLOR } from '@/consts/status'
import { phaseLabel } from '@/consts/realtime'

const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：三张表各自收掉次要列，取消表格内横向滚动 */
const { isMobile: isNarrowTable } = useViewport(1200)
const loading = ref(false)
const snapshot = ref<RealtimeMonitor>(emptySnapshot())
const actingChannel = ref<string | null>(null)
/** 坐席在途通话：监听/耳语/强插都先振铃一台主管分机，接听后进入 */
const liveCalls = ref<CallControlCall[]>([])
const liveError = ref('')
const supervisorSeatId = ref<string | undefined>(readSupervisorSeat())
// 用户手动改过/清空后，不再用登录用户自动覆盖；本轮刷新仍保留选择
const supervisorTouched = ref(false)
const monitorActing = ref('')
/** 强挂进行中的 callId：只让该行转圈，不影响其它行 */
const hangupActingId = ref('')
let timer: number | undefined
let streamAbort: AbortController | undefined
let streamTimer: number | undefined
let streamClosed = false
let streamRefreshTimer: number | undefined

const sessionColumns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '通道', dataIndex: 'channel', width: 130, ellipsis: true },
        { title: '智能体', key: 'agentId', width: 100 },
        { title: '阶段', key: 'phase', width: 80 },
        { title: '开始', dataIndex: 'startedAt', width: 110 },
        { title: '已持续', key: 'durationSeconds', width: 90 },
        { title: '操作', key: 'action', width: 80 }
      ]
    : [
        { title: '通道', dataIndex: 'channel', ellipsis: true },
        { title: '智能体', key: 'agentId' },
        { title: '模型', dataIndex: 'model', ellipsis: true },
        { title: '阶段', key: 'phase' },
        { title: '开始', dataIndex: 'startedAt' },
        { title: '已持续', key: 'durationSeconds' },
        { title: '用户最后一句话', dataIndex: 'lastUserText', ellipsis: true },
        { title: '操作', key: 'action', width: 80 }
      ]
)

const seatColumns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '工号', dataIndex: 'seatNo', width: 80 },
        { title: '姓名', dataIndex: 'name', width: 110 },
        { title: '分机', dataIndex: 'extension', width: 70 },
        { title: '状态', key: 'status', width: 80 },
        { title: '今日通话', dataIndex: 'todayCalls', width: 90, align: 'right' }
      ]
    : [
        { title: '工号', dataIndex: 'seatNo' },
        { title: '姓名', dataIndex: 'name' },
        { title: '分机', dataIndex: 'extension' },
        { title: '状态', key: 'status' },
        { title: '技能组', key: 'queues', ellipsis: true },
        { title: '今日通话', dataIndex: 'todayCalls', align: 'right' },
        { title: '接通率', key: 'todayAnswerRate', align: 'right' }
      ]
)

const liveColumns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '坐席', key: 'seat', width: 130 },
        { title: '客户号码', key: 'target', width: 110 },
        { title: '状态', key: 'callStatus', width: 80 },
        { title: '开始', key: 'startedAt', width: 100 },
        { title: '操作', key: 'action', width: 240 }
      ]
    : [
        { title: '坐席', key: 'seat', width: 150 },
        { title: '分机', dataIndex: 'extension', width: 80 },
        { title: '客户号码', key: 'target' },
        { title: '状态', key: 'callStatus', width: 90 },
        { title: '开始', key: 'startedAt', width: 120 },
        { title: '操作', key: 'action', width: 240 }
      ]
)

const supervisorOptions = computed(() =>
  snapshot.value.seats
    .filter((seat) => !!seat.extension && seat.status !== 0)
    .map((seat) => ({
      value: String(seat.id),
      label: `${seat.extension} · ${seat.name}（${seat.statusName}）`,
      userId: seat.userId == null ? '' : String(seat.userId)
    }))
)

const activeLiveCalls = computed(() =>
  liveCalls.value.filter((call) =>
    ['ANSWERED', 'HOLD', 'CONSULTING', 'CONFERENCE'].includes(call.status)
  )
)

const queueColumns = [
  { title: '技能组', dataIndex: 'showName' },
  { title: '物理队列', dataIndex: 'queueName' },
  { title: '成员', dataIndex: 'members', align: 'right' },
  { title: '可接听', dataIndex: 'available', align: 'right' },
  { title: '暂停', dataIndex: 'paused', align: 'right' }
]

const availableTotal = computed(() =>
  snapshot.value.queues.reduce((sum, queue) => sum + (queue.available || 0), 0)
)

const scopeLabel = (() => {
  const user = getUser()
  return isTenantScope() || (!!user?.tenantCode && user.tenantCode !== '000000') ? '本租户' : '全域'
})()

const summaryCards = computed(() => [
  { label: '在线坐席', value: snapshot.value.summary.online, foot: `${scopeLabel} · 总数 ${snapshot.value.summary.total}` },
  { label: '空闲', value: snapshot.value.summary.idle, foot: '可接听' },
  { label: '通话中', value: snapshot.value.summary.busy, foot: '坐席占用' },
  { label: 'AI 实时会话', value: snapshot.value.sessionCount, foot: '进程内在途' },
  { label: '队列可接听', value: availableTotal.value, foot: '全部技能组合计' }
])

function emptySummary() {
  return { total: 0, online: 0, devicesOnline: 0, idle: 0, busy: 0, rest: 0, afterCall: 0 }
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

const SUPERVISOR_KEY = 'itxinfei-callcenter-monitor-supervisor'

function readSupervisorSeat() {
  return localStorage.getItem(SUPERVISOR_KEY) || undefined
}

function rememberSupervisorSeat() {
  if (supervisorSeatId.value) localStorage.setItem(SUPERVISOR_KEY, supervisorSeatId.value)
  else localStorage.removeItem(SUPERVISOR_KEY)
}

function onSupervisorChange() {
  supervisorTouched.value = true
  rememberSupervisorSeat()
}

/** 当前登录用户绑定了坐席就默认选它；没绑定（例如 admin）仍由主管手选 */
function pickDefaultSupervisor() {
  if (supervisorSeatId.value || supervisorTouched.value) return
  const userId = getUser()?.userId
  if (userId == null) return
  const ownSeat = supervisorOptions.value.find((option) => option.userId && option.userId === String(userId))
  if (ownSeat) supervisorSeatId.value = ownSeat.value
}

function formatSeconds(seconds?: number) {
  const total = Math.max(0, Math.round(seconds || 0))
  const hour = Math.floor(total / 3600)
  const minute = Math.floor((total % 3600) / 60)
  const second = String(total % 60).padStart(2, '0')
  return hour > 0 ? `${hour}:${minute.toString().padStart(2, '0')}:${second}` : `${minute}:${second}`
}

function formatClock(value?: string) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function seatLabel(call: CallControlCall) {
  if (call.seatName && call.seatNo) return `${call.seatName} · ${call.seatNo}`
  return call.seatName || call.seatNo || '—'
}

function callStatusText(call: CallControlCall) {
  if (call.status === 'CONSULTING') return call.thirdChannel ? '咨询中' : '呼叫咨询方'
  if (call.status === 'CONFERENCE') return call.thirdChannel ? '会议中' : '呼叫第三方'
  return call.held || call.status === 'HOLD' ? '保持中' : '通话中'
}

/** 咨询/会议期间监听入口先不给，避免 ChanSpy 把坐席从会议里拽出来 */
function canMonitor(call: CallControlCall) {
  return call.status === 'ANSWERED' || call.status === 'HOLD'
}

const MONITOR_LABELS = { listen: '监听', whisper: '耳语', barge: '强插' } as const

function monitorLiveCall(call: CallControlCall, mode: 'listen' | 'whisper' | 'barge') {
  const supervisorSeat = supervisorSeatId.value
  if (!supervisorSeat) {
    message.warning('先选一台主管分机，监听/耳语/强插都要先振铃主管')
    return
  }
  if (call.seatId != null && String(call.seatId) === supervisorSeat) {
    message.warning('不能用正在通话的坐席自己的分机做监听')
    return
  }
  const extension = snapshot.value.seats.find((seat) => String(seat.id) === supervisorSeat)?.extension
  const label = MONITOR_LABELS[mode]
  const effect =
    mode === 'listen'
      ? '客户和坐席都听不到主管'
      : mode === 'whisper'
        ? '只有坐席能听到主管'
        : '主管直接加入通话，三方都能听见'
  confirmAction({
    title: `${label}通话`,
    content: `将在主管分机 ${extension || supervisorSeat} 上振铃，接听后进入${label}；${effect}。`,
    okText: label,
    okType: mode === 'barge' ? 'danger' : 'primary',
    async onOk() {
      monitorActing.value = `${call.callId}:${mode}`
      try {
        // 先申请一次性监听票据，再携票下发；票据 5 分钟有效、用一次即废。
        // operator 必传：后端要校验「票据只能为本人坐席申请」并把它落进 holder 审计字段
        const ticketRes = await applyMonitorTicket(
          call.callId,
          mode,
          supervisorSeat,
          getUser()?.userId
        )
        await monitorCall(call.callId, mode, supervisorSeat, ticketRes.data.code)
        message.success(`已呼叫主管分机，接听后进入${label}`)
        await fetchSnapshot(false, true)
      } catch (e) {
        message.error(getErrorMessage(e))
      } finally {
        monitorActing.value = ''
      }
    }
  })
}

async function fetchSnapshot(showError = true, silent = false) {
  // 轮询走 silent：不动 loading，表格不遮罩、按钮不转圈，数据直接替换
  if (!silent) loading.value = true
  try {
    const [monitorRes, liveRes] = await Promise.allSettled([fetchRealtimeMonitor(), fetchLiveCalls()])
    if (monitorRes.status === 'fulfilled') {
      const data = monitorRes.value.data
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
      if (supervisorSeatId.value && !supervisorOptions.value.some((option) => option.value === supervisorSeatId.value)) {
        supervisorSeatId.value = undefined
        supervisorTouched.value = false
        rememberSupervisorSeat()
      }
      pickDefaultSupervisor()
    } else if (showError) {
      message.error(getErrorMessage(monitorRes.reason))
    }
    if (liveRes.status === 'fulfilled') {
      liveCalls.value = liveRes.value.data ?? []
      liveError.value = ''
    } else {
      liveCalls.value = []
      liveError.value = getErrorMessage(liveRes.reason)
    }
  } catch (e) {
    if (showError) message.error(getErrorMessage(e))
  } finally {
    if (!silent) loading.value = false
  }
}

/** 强挂：按 callId 同时挂断坐席腿与被叫腿，属于危险动作，必须二次确认 */
function forceHangupLive(call: CallControlCall) {
  const target = call.target || call.extension || call.callId
  confirmAction({
    title: '强制挂断通话',
    content: `确认挂断坐席 ${seatLabel(call)} 与客户 ${target} 的通话？对方会立即断开，无法恢复。`,
    okText: '挂断',
    okType: 'danger',
    async onOk() {
      hangupActingId.value = call.callId
      try {
        await hangupCall(call.callId)
        message.success(`已强制挂断 ${target}`)
        await fetchSnapshot(false)
      } catch (e) {
        message.error(getErrorMessage(e))
      } finally {
        hangupActingId.value = ''
      }
    }
  })
}

function seatQueues(seat: WorkbenchSeat) {
  return seat.queues?.length ? seat.queues.join('、') : '未加入'
}

function hangup(row: RealtimeSession) {
  confirmAction({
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

function scheduleStreamRefresh() {
  if (streamRefreshTimer) window.clearTimeout(streamRefreshTimer)
  streamRefreshTimer = window.setTimeout(() => {
    streamRefreshTimer = undefined
    // SSE 只负责“有变化”，快照仍走一次接口，页面数据口径不变
    fetchSnapshot(false, true)
  }, 300)
}

async function connectStream() {
  if (streamClosed) return
  streamAbort = new AbortController()
  try {
    await streamCallEvents((event) => {
      if (event.callId) scheduleStreamRefresh()
    }, streamAbort.signal)
  } catch (e) {
    if (!streamClosed) console.warn('呼叫事件流断开，准备重连', e)
  } finally {
    if (!streamClosed) streamTimer = window.setTimeout(connectStream, 3000)
  }
}

onMounted(() => {
  fetchSnapshot()
  timer = window.setInterval(() => fetchSnapshot(false, true), 10000)
  connectStream()
})

onBeforeUnmount(() => {
  streamClosed = true
  if (timer) window.clearInterval(timer)
  if (streamTimer) window.clearTimeout(streamTimer)
  if (streamRefreshTimer) window.clearTimeout(streamRefreshTimer)
  streamAbort?.abort()
})
</script>

<template>
  <div class="xf-page monitor-page">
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
        size="small"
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
          <EmptyState compact description="当前没有 AI 实时会话；来电接通后会在这里出现" />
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
        <div>
          <div class="toolbar__title">坐席在途通话</div>
          <div class="muted">监听 / 耳语 / 强插会先振铃主管分机，接听后进入；强插后主管直接加入通话</div>
        </div>
        <div class="supervisor">
          <span class="supervisor__label">主管分机</span>
          <a-select
            v-model:value="supervisorSeatId"
            class="supervisor__select"
            :options="supervisorOptions"
            placeholder="选择一台在线分机"
            show-search
            allow-clear
            option-filter-prop="label"
            @change="onSupervisorChange"
          />
        </div>
      </div>

      <a-table
        v-if="!isMobile"
        :columns="liveColumns"
        :data-source="activeLiveCalls"
        :pagination="false"
        row-key="callId"
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'seat'">{{ seatLabel(record) }}</template>
          <template v-else-if="column.key === 'target'">{{ record.target || '—' }}</template>
          <template v-else-if="column.key === 'callStatus'">
            <a-tag :color="record.held || record.status === 'HOLD' ? 'orange' : 'blue'">
              {{ callStatusText(record) }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'startedAt'">
            {{ formatClock(record.answeredAt || record.createdAt) }}
          </template>
          <template v-else-if="column.key === 'action'">
            <template v-if="canMonitor(record)">
              <a-button
                type="link"
                size="small"
                :loading="monitorActing === `${record.callId}:listen`"
                @click="monitorLiveCall(record, 'listen')"
              >
                监听
              </a-button>
              <a-button
                type="link"
                size="small"
                :loading="monitorActing === `${record.callId}:whisper`"
                @click="monitorLiveCall(record, 'whisper')"
              >
                耳语
              </a-button>
              <a-button
                type="link"
                size="small"
                danger
                :loading="monitorActing === `${record.callId}:barge`"
                @click="monitorLiveCall(record, 'barge')"
              >
                强插
              </a-button>
              <a-button
                type="link"
                size="small"
                danger
                :loading="hangupActingId === record.callId"
                @click="forceHangupLive(record)"
              >
                强挂
              </a-button>
            </template>
            <span v-else class="muted">咨询/会议中不监听</span>
          </template>
        </template>
        <template #emptyText>
          <EmptyState
            compact
            :description="liveError ? '在途通话暂时取不到，点重新加载再试' : '当前没有坐席在通话'"
          >
            <template v-if="liveError" #action>
              <a-button size="small" type="link" @click="fetchSnapshot">重新加载</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <MobileCardList
        v-else
        :items="activeLiveCalls"
        :empty-description="liveError ? '在途通话暂时取不到，点重新加载再试' : '当前没有坐席在通话'"
      >
        <template v-if="liveError" #empty-action>
          <a-button size="small" type="link" @click="fetchSnapshot">重新加载</a-button>
        </template>
        <template #item="{ item }">
          <div class="mono-card">
            <div class="mono-card__head">
              <div class="mono-card__title">{{ seatLabel(item) }}</div>
              <a-tag :color="item.held || item.status === 'HOLD' ? 'orange' : 'blue'">
                {{ callStatusText(item) }}
              </a-tag>
            </div>
            <div class="mono-card__meta">分机 {{ item.extension || '—' }} · 客户 {{ item.target || '—' }}</div>
            <div class="mono-card__meta">开始 {{ formatClock(item.answeredAt || item.createdAt) }}</div>
            <div class="mono-card__actions">
              <template v-if="canMonitor(item)">
                <a-button size="small" @click="monitorLiveCall(item, 'listen')">监听</a-button>
                <a-button size="small" @click="monitorLiveCall(item, 'whisper')">耳语</a-button>
                <a-button size="small" danger @click="monitorLiveCall(item, 'barge')">强插</a-button>
                <a-button size="small" danger :loading="hangupActingId === item.callId" @click="forceHangupLive(item)">
                  强挂
                </a-button>
              </template>
              <span v-else class="muted">咨询/会议中不监听</span>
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
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'status'">
            <a-tag :color="SEAT_STATUS_COLOR[record.status] ?? 'default'">{{ record.statusName }}</a-tag>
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
              <a-tag :color="SEAT_STATUS_COLOR[item.status] ?? 'default'">{{ item.statusName }}</a-tag>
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
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'available'">
            <a-tag :color="record.available > 0 ? XF_STATUS_COLOR.active : XF_STATUS_COLOR.error">
              {{ record.available }}
            </a-tag>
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
              <a-tag :color="item.available > 0 ? XF_STATUS_COLOR.active : XF_STATUS_COLOR.error">
                可接听 {{ item.available }}
              </a-tag>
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
  justify-content: space-between;
}

.toolbar__title {
  font-weight: 600;
}

.supervisor {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
}

.supervisor__label {
  flex: none;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
}

.supervisor__select {
  width: 240px;
}

.muted {
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
}

.mono-card {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  font-size: var(--xf-font-sm);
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
  color: var(--xf-text-2);
}

.mono-card__text {
  margin-top: var(--xf-gap-2xs);
  padding: var(--xf-gap-xs) var(--xf-gap-xs);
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
  display: flex;
  flex-wrap: wrap;
  gap: var(--xf-gap-xs);
  margin-top: var(--xf-gap-xs);
}

@media (max-width: 900px) {
  .supervisor {
    width: 100%;
  }

  .supervisor__select {
    flex: 1 1 0;
    width: 0;
    min-width: 0;
  }
}
</style>
