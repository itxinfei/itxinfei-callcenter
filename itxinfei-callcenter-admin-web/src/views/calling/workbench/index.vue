<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import {
  checkOutSeat,
  fetchSeatBoard,
  resumeSeat,
  type WorkbenchBoard,
  type WorkbenchSeat
} from '@/apis/seatWorkbench'
import { changeSeatStatus, SEAT_STATUS_OPTIONS } from '@/apis/seat'
import { getUser } from '@/utils/auth'
import { getErrorMessage } from '@/utils/error'
import {
  cancelConsultCall,
  completeConsultCall,
  endConferenceCall,
  fetchLiveCalls,
  hangupCall,
  holdCall,
  streamCallEvents,
  unholdCall,
  type CallControlCall
} from '@/apis/callControl'
import { fetchScreenPop, type ScreenPop } from '@/apis/screenPop'
import SeatAssistantPanel from '@/components/SeatAssistantPanel.vue'
import { useViewport } from '@/composables/useViewport'
import { XF_STATUS_COLOR } from '@/consts/status'
import WorkbenchPopDrawer from './components/WorkbenchPopDrawer.vue'
import WorkbenchCustomerDialog from './components/WorkbenchCustomerDialog.vue'
import WorkbenchTransferDialog from './components/WorkbenchTransferDialog.vue'
import WorkbenchDialDialog from './components/WorkbenchDialDialog.vue'
import WorkbenchSeatTable from './components/WorkbenchSeatTable.vue'
import WorkbenchSeatCards from './components/WorkbenchSeatCards.vue'
import WorkbenchQueuePanel from './components/WorkbenchQueuePanel.vue'
import SeatCheckInDialog from '@/views/calling/seat/components/SeatCheckInDialog.vue'
import type { TransferMode } from './components/types'


const { isMobile } = useViewport()
const loading = ref(false)
const actingId = ref<string | number | null>(null)
/** 顶栏「我的状态」提交中：与表格行的 actingId 分开，避免误让某一行也转圈 */
const myStatusSubmitting = ref(false)
/** 当前登录账号绑定的坐席，顶栏状态切换只切自己 */
const mySeat = computed<WorkbenchSeat | null>(() => {
  const userId = getUser()?.userId
  if (userId == null) return null
  return board.value.seats.find((seat) => seat.userId != null && String(seat.userId) === String(userId)) ?? null
})
/** 离线要先签入、通话中由 Asterisk 事件驱动，两者后端都会拒绝，直接禁用并说明原因 */
const canSwitchMyStatus = computed(
  () => !!mySeat.value && mySeat.value.status !== 0 && mySeat.value.status !== 2
)
const mySeatStatusHint = computed(() => {
  if (!mySeat.value) return '当前账号未绑定坐席，先在「坐席与技能」绑定坐席后再切换状态'
  if (mySeat.value.status === 0) return '坐席离线，先签入再切换状态'
  if (mySeat.value.status === 2) return '通话中由 Asterisk 事件驱动，挂断后自动转话后处理，不能手动改'
  return '切到小休或话后处理后，技能组队列暂停派单'
})
const board = ref<WorkbenchBoard>({ summary: emptySummary(), seats: [], queues: [] })
/** 通话中坐席的在途通话，按坐席 ID 缓存，用于区分"保持中"还是"通话中" */
const liveCalls = ref<Record<string, CallControlCall | undefined>>({})
/** 来电弹屏：号码脱敏，只带本通电话与历史概况 */
const screenPop = ref<ScreenPop | null>(null)
const popVisible = ref(false)
const popLoading = ref(false)
/** 已经弹过的 callId，避免同一通电话每轮轮询都重新弹 */
const poppedCallIds = new Set<string>()
/** AI 助手抽屉：按在途通话的 linkedId 订阅实时转写与预警 */
const assistantOpen = ref(false)
const assistantLinkedId = ref('')
const assistantTitle = ref('')

function openAssistant(seat: WorkbenchSeat) {
  const call = liveCalls.value[String(seat.id)]
  if (!call?.linkedId) return
  assistantLinkedId.value = call.linkedId
  assistantTitle.value = `${seat.name || seat.seatNo} · ${seat.extension}`
  assistantOpen.value = true
}
/** 盲转/咨询转/三方会议共用「转接目标」弹窗，差异只在提交接口和说明 */
const transferVisible = ref(false)
const transferMode = ref<TransferMode>('blind')
const transferSeat = ref<WorkbenchSeat | null>(null)
const transferCall = ref<CallControlCall | null>(null)
let timer: number | undefined
let streamAbort: AbortController | undefined
let streamTimer: number | undefined
let streamClosed = false

/** 1200 以下内容区不到 960，十一列塞不下；收掉「设备注册/今日通话/已接听/接通率」，只留在途状态和时长 */
const { isMobile: isNarrowTable } = useViewport(1200)


const summaryCards = computed(() => [
  { label: '坐席总数', value: board.value.summary.total, foot: '本租户 · 含离线' },
  { label: '已签入', value: board.value.summary.online, foot: '本租户 · 非离线' },
  { label: '设备在线', value: board.value.summary.devicesOnline, foot: '本租户 · 话机已注册' },
  { label: '空闲', value: board.value.summary.idle, foot: '本租户 · 可接听' },
  { label: '通话中', value: board.value.summary.busy, foot: '本租户 · 正在服务' },
  { label: '小休 / 话后', value: `${board.value.summary.rest} / ${board.value.summary.afterCall}`, foot: '本租户 · 暂不派单' }
])

function liveStatus(seat: WorkbenchSeat) {
  return liveCalls.value[String(seat.id)]?.status
}

/** 通话语义比坐席状态更具体：咨询、会议、呼叫第三方都要能在行内看出来 */
function liveStatusLabel(seat: WorkbenchSeat) {
  const call = liveCalls.value[String(seat.id)]
  if (!call) return ''
  if (call.status === 'CONSULTING') return call.thirdJoined ? '咨询中' : '呼叫咨询方'
  if (call.status === 'CONFERENCE') return call.thirdJoined ? '会议中' : '呼叫第三方'
  if (call.held || call.status === 'HOLD') return '保持中'
  return ''
}

function liveStatusColor(seat: WorkbenchSeat) {
  const call = liveCalls.value[String(seat.id)]
  if (!call) return undefined
  // 咨询中 / 会议中都属于「通话进行中」的细分，统一走色板蓝；保持走橙，不使用色板外的紫
  if (call.status === 'CONSULTING' || call.status === 'CONFERENCE') return XF_STATUS_COLOR.running
  if (call.held || call.status === 'HOLD') return XF_STATUS_COLOR.pending
  return undefined
}

/** AI 助手只服务「通话中且有实时转写流（linkedId）」的坐席；桌面两处与移动端共用，避免各写一遍 */
function canOpenAssistant(seat: WorkbenchSeat) {
  return seat.status === 2 && !!liveCalls.value[String(seat.id)]?.linkedId
}

/**
 * 坐席状态文案统一取前端 SEAT_STATUS_OPTIONS（与坐席管理、技能组成员等页同口径），
 * 后端 statusName 仅作兜底，避免字段缺失时渲染成空标签。
 */
function seatStatusLabel(seat: WorkbenchSeat) {
  return (
    liveStatusLabel(seat) ||
    SEAT_STATUS_OPTIONS.find((item) => item.value === seat.status)?.label ||
    seat.statusName ||
    '离线'
  )
}

function emptySummary() {
  return { total: 0, online: 0, devicesOnline: 0, idle: 0, busy: 0, rest: 0, afterCall: 0 }
}

async function fetchBoard(showError = true, silent = false) {
  // 8 秒轮询与操作后刷新都走 silent：不遮表、不转按钮，数据直接替换
  if (!silent) loading.value = true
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
    if (!silent) loading.value = false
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
        const active = calls.find((item) =>
          ['ANSWERED', 'HOLD', 'CONSULTING', 'CONFERENCE'].includes(item.status)
        ) ?? calls[0]
        return [String(seat.id), active] as const
      } catch {
        return [String(seat.id), undefined] as const
      }
    })
  )
  liveCalls.value = Object.fromEntries(entries)
  // 新接通的一通电话自动弹屏：坐席刚接起来就把对方资料亮出来，不用手点
  const fresh = entries.find(([, call]) => {
    if (!call) return false
    if (call.status !== 'ANSWERED' && call.status !== 'HOLD') return false
    return !poppedCallIds.has(call.callId)
  })
  if (fresh?.[1]) {
    const seatId = Number(fresh[0])
    await openPop(seatId, fresh[1].callId)
  }
}

/**
 * 拉弹屏数据。callId 传入时记录为"已弹过"，手动点资料不记录。
 */
async function openPop(seatId: number | string, callId?: string) {
  if (callId) poppedCallIds.add(callId)
  popVisible.value = true
  popLoading.value = true
  try {
    const res = await fetchScreenPop(seatId)
    screenPop.value = res.data ?? null
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    popLoading.value = false
  }
}

/** 就地建档弹窗：表单与提交在子组件内，保存成功后回到父页刷新弹屏 */
const custVisible = ref(false)

function openCustomerForm() {
  custVisible.value = true
}

async function onCustomerSaved(seatId: number | string) {
  await openPop(seatId)
}

/** 外呼弹窗：后端 originate 只校验坐席与分机，登记状态由页面把关（只允许空闲坐席主动呼出） */
const dialVisible = ref(false)
const dialSeat = ref<WorkbenchSeat | null>(null)

function openDial(seat: WorkbenchSeat) {
  dialSeat.value = seat
  dialVisible.value = true
}

async function onDialSubmitted() {
  await fetchBoard(false, true)
  await refreshLiveCalls()
}

/** 保持/恢复/挂断都先按坐席反查在途通话，呼入通话没有点击外呼会话 */
async function actCall(seat: WorkbenchSeat, action: 'hold' | 'unhold' | 'hangup') {
  actingId.value = seat.id
  try {
    const res = await fetchLiveCalls(seat.id)
    const list = res.data ?? []
    const active = list.find((item) => item.status === 'ANSWERED' || item.status === 'HOLD')
    const pending = list.find((item) => item.status === 'RINGING' || item.status === 'ORIGINATING')
    if (!active) {
      // 拨出去但坐席还没接、或坐席接了被叫还在振铃：会话在，只是没接通，挂断就是取消这通呼叫
      if (action === 'hangup' && pending) {
        await hangupCall(pending.callId)
        message.success(`已取消 ${seat.name} 的呼叫`)
        await fetchBoard(false, true)
        return
      }
      message.warning(
        action === 'hangup'
          ? '这通电话不在系统会话里可能来自话机直拨或外部占用，挂断要走话机；页面会在通道消失后自动转「话后处理」并回空闲'
          : '该坐席当前没有可操作的桥接通话'
      )
      return
    }
    if (action === 'hold') {
      await holdCall(active.callId)
    } else if (action === 'unhold') {
      await unholdCall(active.callId)
    } else {
      await hangupCall(active.callId)
    }
    message.success(
      action === 'hold'
        ? `已保持 ${seat.name} 的通话`
        : action === 'unhold'
          ? `已恢复 ${seat.name} 的通话`
          : `已挂断 ${seat.name} 的通话`
    )
    await fetchBoard(false, true)
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    actingId.value = null
  }
}

/** 打开转接/咨询/会议弹窗：先反查这通在途通话，避免对空坐席发起 */
async function openTransfer(seat: WorkbenchSeat, mode: TransferMode = 'blind') {
  actingId.value = seat.id
  try {
    const res = await fetchLiveCalls(seat.id)
    const active = (res.data ?? []).find((item) => item.status === 'ANSWERED' || item.status === 'HOLD')
    if (!active) {
      message.warning('该坐席当前没有可操作的接通通话')
      return
    }
    if (active.held) {
      message.warning('通话保持中，先“恢复”再操作')
      return
    }
    transferMode.value = mode
    transferSeat.value = seat
    transferCall.value = active
    transferVisible.value = true
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    actingId.value = null
  }
}

/** 咨询/会议阶段的二次动作都先按坐席反查当前通话 */
async function actSpecial(seat: WorkbenchSeat, action: 'complete' | 'cancel' | 'end') {
  const call = liveCalls.value[String(seat.id)]
  if (!call) {
    message.warning('该坐席当前没有在途通话')
    return
  }
  actingId.value = seat.id
  try {
    if (action === 'complete') {
      await completeConsultCall(call.callId)
      message.success('咨询转已完成，客户已转给被咨询方')
    } else if (action === 'cancel') {
      await cancelConsultCall(call.callId)
      message.success('已取消咨询，双方通话恢复')
    } else {
      await endConferenceCall(call.callId)
      message.success('会议已结束，双方通话恢复')
    }
    await fetchBoard(false, true)
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    actingId.value = null
  }
}

/** 签入要先选外呼线路，所以「签入」先开对话框，签出/恢复还是直接调接口 */
const checkInOpen = ref(false)
const checkInTarget = ref<WorkbenchSeat | null>(null)

async function act(seat: WorkbenchSeat, action: 'in' | 'out' | 'resume') {
  if (action === 'in') {
    checkInTarget.value = seat
    checkInOpen.value = true
    return
  }
  actingId.value = seat.id
  try {
    await (action === 'out' ? checkOutSeat : resumeSeat)(seat.id)
    message.success(action === 'out' ? `${seat.name} 已签出` : `${seat.name} 已恢复空闲`)
    await fetchBoard(false, true)
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    actingId.value = null
  }
}

/** 顶栏状态切换：切到小休/话后处理后由后端同步队列暂停派单，切回空闲恢复派单 */
async function onMyStatusChange(event: { target: { value: unknown } }) {
  const seat = mySeat.value
  const target = Number(event?.target?.value)
  if (!seat || (target !== 1 && target !== 3 && target !== 4) || target === seat.status) return
  myStatusSubmitting.value = true
  try {
    await changeSeatStatus(seat.id, target)
    const label = target === 1 ? '空闲' : target === 3 ? '小休' : '话后处理'
    message.success(`已切换为${label}`)
    await fetchBoard(false, true)
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    myStatusSubmitting.value = false
  }
}

let streamRefreshTimer: number | undefined

/** SSE 事件到达后合并刷新，AMI 一串事件只打一次接口 */
function scheduleStreamRefresh() {
  if (streamRefreshTimer) window.clearTimeout(streamRefreshTimer)
  streamRefreshTimer = window.setTimeout(() => {
    streamRefreshTimer = undefined
    fetchBoard(false, true)
  }, 400)
}

async function connectStream() {
  if (streamClosed) return
  streamAbort = new AbortController()
  try {
    await streamCallEvents((event) => {
      if (event.callId) scheduleStreamRefresh()
    }, streamAbort.signal)
  } catch (e) {
    if (!streamClosed) {
      // 断线不打扰用户，3 秒后重连，轮询兜底仍在跑
      console.warn('呼叫事件流断开，准备重连', e)
    }
  } finally {
    if (!streamClosed) {
      streamTimer = window.setTimeout(connectStream, 3000)
    }
  }
}

onMounted(() => {
  fetchBoard()
  timer = window.setInterval(() => fetchBoard(false, true), 8000)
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
  <WorkbenchPopDrawer
    v-model="popVisible"
    :loading="popLoading"
    :pop="screenPop"
    :is-mobile="isMobile"
    @open-customer="openCustomerForm"
  />

  <WorkbenchCustomerDialog
    v-model="custVisible"
    :masked-phone="screenPop?.maskedPhone"
    :seat-id="screenPop?.seatId"
    :is-mobile="isMobile"
    @saved="onCustomerSaved"
  />

  <WorkbenchTransferDialog
    v-model="transferVisible"
    :mode="transferMode"
    :seat="transferSeat"
    :call="transferCall"
    :seats="board.seats"
    :is-mobile="isMobile"
    @submitted="fetchBoard(false, true)"
  />

  <WorkbenchDialDialog
    v-model="dialVisible"
    :seat="dialSeat"
    :is-mobile="isMobile"
    @submitted="onDialSubmitted"
  />

  <SeatAssistantPanel
    :open="assistantOpen"
    :linked-id="assistantLinkedId"
    :title="assistantTitle"
    @close="assistantOpen = false"
  />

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
        <div class="toolbar__right toolbar__actions">
          <span class="xf-field__label">我的状态</span>
          <el-tooltip content="mySeatStatusHint">
            <el-radio-group
              :value="mySeat?.status"
              :disabled="!canSwitchMyStatus || myStatusSubmitting"
              size="small"
              @change="onMyStatusChange"
            >
              <el-radio-button :value="1">空闲</el-radio-button>
              <el-radio-button :value="3">小休</el-radio-button>
              <el-radio-button :value="4">话后处理</el-radio-button>
            </el-radio-group>
          </el-tooltip>
          <el-button :loading="loading" @click="fetchBoard()">
            <Refresh />
            刷新
          </el-button>
        </div>
      </div>
      <div class="hint">每 8 秒自动刷新。签入要求坐席已启用并绑定分机；通话中不允许签出；顶栏「我的状态」可切换空闲 / 小休 / 话后处理，切到小休或话后队列暂停派单。</div>

      <WorkbenchSeatTable
        v-if="!isMobile"
        :seats="board.seats"
        :loading="loading"
        :narrow="isNarrowTable"
        :acting-id="actingId"
        :live-calls="liveCalls"
        :live-status="liveStatus"
        :live-status-color="liveStatusColor"
        :seat-status-label="seatStatusLabel"
        :can-open-assistant="canOpenAssistant"
        @act="act"
        @act-call="actCall"
        @act-special="actSpecial"
        @open-dial="openDial"
        @open-pop="openPop"
        @open-transfer="openTransfer"
        @open-assistant="openAssistant"
      />
      <WorkbenchSeatCards
        v-else
        :seats="board.seats"
        :loading="loading"
        :acting-id="actingId"
        :live-calls="liveCalls"
        :live-status="liveStatus"
        :live-status-color="liveStatusColor"
        :seat-status-label="seatStatusLabel"
        :can-open-assistant="canOpenAssistant"
        @act="act"
        @act-call="actCall"
        @act-special="actSpecial"
        @open-dial="openDial"
        @open-pop="openPop"
        @open-transfer="openTransfer"
        @open-assistant="openAssistant"
      />
    </div>

    <WorkbenchQueuePanel :queues="board.queues" />

    <SeatCheckInDialog
      :open="checkInOpen"
      :seat="checkInTarget"
      @update:open="checkInOpen = $event"
      @checked-in="fetchBoard(false, true)"
    />
  </div>
</template>

<style scoped lang="less">
.workbench-page {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-md);
}

.toolbar__title {
  font-weight: 600;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: var(--xf-gap);
}

@media (max-width: 1440px) {
  .stat-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 768px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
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

.hint {
  margin-bottom: var(--xf-gap);
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
}
</style>
