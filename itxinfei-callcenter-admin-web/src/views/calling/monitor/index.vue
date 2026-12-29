<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  fetchRealtimeMonitor,
  hangupRealtimeSession,
  type RealtimeMonitor,
  type RealtimeSession
} from '@/apis/monitor'
import { fetchLiveCalls, monitorCall, applyMonitorTicket, streamCallEvents, hangupCall, type CallControlCall } from '@/apis/callControl'
import { getErrorMessage } from '@/utils/error'
import { getUser, isTenantScope } from '@/utils/auth'
import { useViewport } from '@/composables/useViewport'
import MonitorStatCards from './components/MonitorStatCards.vue'
import MonitorSessionsCard from './components/MonitorSessionsCard.vue'
import MonitorLiveCallsCard from './components/MonitorLiveCallsCard.vue'
import MonitorSeatsCard from './components/MonitorSeatsCard.vue'
import MonitorQueuesCard from './components/MonitorQueuesCard.vue'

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
    <MonitorStatCards :summary-cards="summaryCards" />

    <MonitorSessionsCard
      :loading="loading"
      :snapshot="snapshot"
      :is-mobile="isMobile"
      :is-narrow-table="isNarrowTable"
      :acting-channel="actingChannel"
      :hangup="hangup"
      :fetch-snapshot="fetchSnapshot"
    />

    <MonitorLiveCallsCard
      v-model:supervisorSeatId="supervisorSeatId"
      :supervisor-options="supervisorOptions"
      :active-live-calls="activeLiveCalls"
      :live-error="liveError"
      :monitor-acting="monitorActing"
      :hangup-acting-id="hangupActingId"
      :is-mobile="isMobile"
      :is-narrow-table="isNarrowTable"
      :on-supervisor-change="onSupervisorChange"
      :monitor-live-call="monitorLiveCall"
      :force-hangup-live="forceHangupLive"
      :fetch-snapshot="fetchSnapshot"
    />

    <MonitorSeatsCard :snapshot="snapshot" :is-mobile="isMobile" :is-narrow-table="isNarrowTable" />

    <MonitorQueuesCard :snapshot="snapshot" :is-mobile="isMobile" />
  </div>
</template>

<style scoped lang="less">
.monitor-page {
  gap: var(--xf-gap-md);
}
</style>
