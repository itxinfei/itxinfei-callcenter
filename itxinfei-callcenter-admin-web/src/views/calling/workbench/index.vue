<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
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
import { changeSeatStatus } from '@/apis/seat'
import { getUser } from '@/utils/auth'
import { getErrorMessage } from '@/utils/error'
import { fetchLiveCalls, hangupCall, holdCall, transferCall as transferCallApi, unholdCall, consultCall, completeConsultCall, cancelConsultCall, conferenceCall, endConferenceCall, originateCall, streamCallEvents, type CallControlCall } from '@/apis/callControl'
import { fetchScreenPop, type ScreenPop } from '@/apis/screenPop'
import { CUSTOMER_LEVEL_COLORS, CUSTOMER_LEVEL_LABELS, saveCustomerFromSeat } from '@/apis/customer'
import { createTicketFromSeat } from '@/apis/ticket'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import SeatAssistantPanel from '@/components/SeatAssistantPanel.vue'
import { useViewport } from '@/composables/useViewport'
import { SEAT_STATUS_COLOR, XF_STATUS_COLOR } from '@/consts/status'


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
type TransferMode = 'blind' | 'consult' | 'conference'
const transferVisible = ref(false)
const transferSaving = ref(false)
const transferMode = ref<TransferMode>('blind')
const transferSeat = ref<WorkbenchSeat | null>(null)
const transferCall = ref<CallControlCall | null>(null)
const transferTarget = ref('')
const transferError = ref('')
let timer: number | undefined
let streamAbort: AbortController | undefined
let streamTimer: number | undefined
let streamClosed = false

/** 1200 以下内容区不到 960，十一列塞不下；收掉「设备注册/今日通话/已接听/接通率」，只留在途状态和时长 */
const { isMobile: isNarrowTable } = useViewport(1200)

const seatColumns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '工号', dataIndex: 'seatNo', width: 76 },
        { title: '姓名', dataIndex: 'name', width: 120 },
        { title: '分机', dataIndex: 'extension', width: 60 },
        { title: '状态', key: 'status', width: 76 },
        { title: '技能组', key: 'queues', width: 100, ellipsis: true },
        { title: '通话时长', key: 'todayTalkSeconds', width: 90, align: 'right' },
        { title: '操作', key: 'action', width: 180 }
      ]
    : [
        // 八列合计 928 ≤ 1280 档内容宽 958：原先「今日通话/已接听/接通率/通话时长」四列
        // 只分到 64px 必换行，合并为一列「今日数据」双行主副信息
        { title: '工号', dataIndex: 'seatNo', width: 80 },
        { title: '姓名', dataIndex: 'name', width: 112 },
        { title: '分机', dataIndex: 'extension', width: 72 },
        { title: '状态', key: 'status', width: 90 },
        { title: '设备注册', key: 'device', width: 100 },
        { title: '技能组', key: 'queues', width: 116, ellipsis: true },
        { title: '今日数据', key: 'today', width: 172 },
        { title: '操作', key: 'action', width: 192 }
      ]
)

const queueColumns = [
  { title: '技能组', dataIndex: 'showName' },
  { title: '物理队列', dataIndex: 'queueName' },
  { title: '成员', dataIndex: 'members', align: 'right' as const },
  { title: '可接听', dataIndex: 'available', align: 'right' as const },
  { title: '无停', dataIndex: 'paused', align: 'right' as const }
]

const summaryCards = computed(() => [
  { label: '坐席总数', value: board.value.summary.total, foot: '本租户 · 含离线' },
  { label: '已签入', value: board.value.summary.online, foot: '本租户 · 非离线' },
  { label: '设备在线', value: board.value.summary.devicesOnline, foot: '本租户 · 话机已注册' },
  { label: '空闲', value: board.value.summary.idle, foot: '本租户 · 可接听' },
  { label: '通话中', value: board.value.summary.busy, foot: '本租户 · 正在服务' },
  { label: '小休 / 话后', value: `${board.value.summary.rest} / ${board.value.summary.afterCall}`, foot: '无停接听' }
])

/** 可转接的分机：排除当前坐席自己，避免把客户转回同一分机 */
const transferOptions = computed(() =>
  board.value.seats
    .filter((seat) => seat.extension && seat.id !== transferSeat.value?.id)
    .map((seat) => ({ value: seat.extension as string, label: `${seat.extension} · ${seat.name}` }))
)

const transferTitle = computed(() =>
  transferMode.value === 'consult' ? '咨询转' : transferMode.value === 'conference' ? '三方会议' : '转接通话'
)

const transferHint = computed(() => {
  if (transferMode.value === 'consult') {
    return `客户先听等待音乐，${transferSeat.value?.name || '坐席'} 与被咨询方通话；确认后点“完成咨询”把客户转过去。`
  }
  if (transferMode.value === 'conference') {
    return `客户、${transferSeat.value?.name || '坐席'} 与第三方同时进入会议；会议结束前三方都能听见。`
  }
  return `转接后 ${transferSeat.value?.name || '当前坐席'} 会退出这通电话，客户直接与目标通话。`
})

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

/** 百分比字段缺失时给占位符，避免出现 undefined% */
function pct(value?: number | null) {
  return value == null ? '—' : `${value}%`
}

function emptySummary() {
  return { total: 0, online: 0, devicesOnline: 0, idle: 0, busy: 0, rest: 0, afterCall: 0 }
}

function formatTime(value?: string) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${date.getMonth() + 1}-${date.getDate()} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function formatSeconds(seconds?: number) {
  const total = Math.max(0, Math.round(seconds || 0))
  const hour = Math.floor(total / 3600)
  const minute = Math.floor((total % 3600) / 60)
  const second = String(total % 60).padStart(2, '0')
  return hour > 0 ? `${hour}:${minute.toString().padStart(2, '0')}:${second}` : `${minute}:${second}`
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

/** 弹屏标签是逗号分隔的字符串，拆成数组再渲染 */
function tagList(tags?: string) {
  if (!tags) return []
  return tags
    .split(',')
    .map((item) => item.trim())
    .filter((item) => item)
}

/** 弹屏一键建单：号码和 LinkedID 由后端从这通电话补齐，前端不传（也传不了）脱敏号码 */
async function createTicketForPop() {
  const pop = screenPop.value
  if (!pop) return
  try {
    await createTicketFromSeat(pop.seatId, '')
    message.success('已建单，可到"工单"里跟进')
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

/**
 * 弹屏就地建档。号码不让填——屏幕上只有脱敏值，后端会从这通电话取全号，
 * 填了反而会存成假号码。
 */
const custVisible = ref(false)
const custSaving = ref(false)
const custForm = reactive({
  name: '',
  company: '',
  tags: '',
  level: 1,
  remark: ''
})

function openCustomerForm() {
  custForm.name = ''
  custForm.company = ''
  custForm.tags = ''
  custForm.level = 1
  custForm.remark = ''
  custVisible.value = true
}

async function submitCustomer() {
  const pop = screenPop.value
  if (!pop) return
  custSaving.value = true
  try {
    await saveCustomerFromSeat(
      pop.seatId,
      {
        name: custForm.name.trim(),
        company: custForm.company.trim(),
        tags: custForm.tags.trim(),
        level: custForm.level,
        remark: custForm.remark.trim()
      }
    )
    message.success('已建档，弹屏会显示客户姓名')
    custVisible.value = false
    await openPop(pop.seatId)
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    custSaving.value = false
  }
}

/** 打开外呼弹窗：后端 originate 只校验坐席与分机，登记状态由页面把关（只允许空闲坐席主动呼出） */
const dialVisible = ref(false)
const dialSeat = ref<WorkbenchSeat | null>(null)
const dialTarget = ref('')
const dialLoading = ref(false)
const dialError = ref('')

function openDial(seat: WorkbenchSeat) {
  dialSeat.value = seat
  dialTarget.value = ''
  dialError.value = ''
  dialVisible.value = true
}

const DIAL_PATTERN = /^[\d*#+-]{3,20}$/

async function submitDial() {
  if (!dialSeat.value?.id) return
  const target = dialTarget.value.replace(/\s/g, '')
  if (!target) {
    dialError.value = '先填被叫号码'
    return
  }
  if (!DIAL_PATTERN.test(target)) {
    dialError.value = '号码只允许数字、*、#、+，长度 3–20 位'
    return
  }
  dialError.value = ''
  dialLoading.value = true
  try {
    await originateCall({ seatId: dialSeat.value.id, target })
    message.success(`已向 ${target} 发起呼叫，先接起坐席话机，客户那头才会响`)
    dialVisible.value = false
    await fetchBoard(false, true)
    await refreshLiveCalls()
  } catch (e) {
    dialError.value = getErrorMessage(e)
  } finally {
    dialLoading.value = false
  }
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
    transferTarget.value = ''
    transferError.value = ''
    transferVisible.value = true
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    actingId.value = null
  }
}

async function submitTransfer() {
  const target = transferTarget.value.trim()
  if (!/^[0-9*#+]{2,32}$/.test(target)) {
    transferError.value = '只能填分机号或外部号码，2–32 位数字，可带 * # +'
    return
  }
  if (target === transferSeat.value?.extension) {
    transferError.value = '不能转给当前坐席自己的分机'
    return
  }
  if (!transferCall.value) {
    transferError.value = '没有可操作的在途通话'
    return
  }
  transferSaving.value = true
  try {
    if (transferMode.value === 'consult') {
      await consultCall(transferCall.value.callId, target)
      message.success(`已呼叫 ${target}，接通后可完成或取消咨询`)
    } else if (transferMode.value === 'conference') {
      await conferenceCall(transferCall.value.callId, target)
      message.success(`正在邀请 ${target} 进入会议`)
    } else {
      await transferCallApi(transferCall.value.callId, target)
      message.success(`已转接至 ${target}`)
    }
    transferVisible.value = false
    await fetchBoard(false, true)
  } catch (e) {
    transferError.value = getErrorMessage(e)
  } finally {
    transferSaving.value = false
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

async function act(seat: WorkbenchSeat, action: 'in' | 'out' | 'resume') {
  actingId.value = seat.id
  try {
    const call = action === 'in' ? checkInSeat : action === 'out' ? checkOutSeat : resumeSeat
    await call(seat.id)
    message.success(action === 'in' ? `${seat.name} 已签入` : action === 'out' ? `${seat.name} 已签出` : `${seat.name} 已恢复空闲`)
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
  <a-drawer v-model:open="popVisible" title="来电弹屏" placement="right" :width="isMobile ? '100%' : 480">
    <a-spin :spinning="popLoading">
      <template v-if="screenPop">
        <div class="pop-phone">{{ screenPop.maskedPhone || '当前没有在途通话' }}</div>
        <div v-if="screenPop.customer" class="pop-customer">
          <div class="pop-customer__head">
            <span class="pop-customer__name">{{ screenPop.customer.name || '已建档（未填姓名）' }}</span>
            <a-tag :color="CUSTOMER_LEVEL_COLORS[screenPop.customer.level ?? 1]">
              {{ CUSTOMER_LEVEL_LABELS[screenPop.customer.level ?? 1] }}
            </a-tag>
          </div>
          <div v-if="screenPop.customer.company" class="pop-meta">{{ screenPop.customer.company }}</div>
          <a-space v-if="tagList(screenPop.customer.tags).length" wrap size="small" class="pop-tags">
            <a-tag v-for="tag in tagList(screenPop.customer.tags)" :key="tag">{{ tag }}</a-tag>
          </a-space>
          <div v-if="screenPop.customer.remark" class="pop-remark">{{ screenPop.customer.remark }}</div>
        </div>
        <div v-else class="pop-stranger">
          <span class="pop-meta">陌生号码，还没建档</span>
          <a-button type="link" size="small" @click="openCustomerForm">建档</a-button>
        </div>
        <div class="pop-meta">
          {{ screenPop.seatName }}
          <span v-if="screenPop.extension">· 分机 {{ screenPop.extension }}</span>
        </div>
        <div v-if="screenPop.callState" class="pop-meta">本次 {{ screenPop.callState }}</div>
        <a-button type="primary" size="small" class="pop-ticket" @click="createTicketForPop">
          一键建单
        </a-button>
        <div class="pop-stats">
          <div class="pop-stat">
            <b>{{ screenPop.totalCalls }}</b>
            <span>历史来电</span>
          </div>
          <div class="pop-stat">
            <b>{{ screenPop.connectedCalls }}</b>
            <span>接通</span>
          </div>
          <div class="pop-stat">
            <b>{{ pct(screenPop.connectRate) }}</b>
            <span>接听率</span>
          </div>
        </div>
        <div class="pop-title">最近通话</div>
        <EmptyState v-if="!screenPop.recent?.length" description="没有历史通话" />
        <div v-for="(row, index) in screenPop.recent" :key="index" class="pop-row">
          <span>{{ formatTime(row.callTime) }}</span>
          <span>{{ row.state || '—' }}</span>
          <span>{{ formatSeconds(row.durationSeconds) }}</span>
        </div>
      </template>
      <EmptyState v-else description="暂无弹屏数据" />
    </a-spin>
  </a-drawer>

  <a-modal v-model:open="custVisible" title="就地建档" :width="isMobile ? '100%' : 640" :confirm-loading="custSaving" @ok="submitCustomer">
    <a-form layout="vertical">
      <a-form-item label="号码">
        <a-input :value="screenPop?.maskedPhone" disabled />
        <div class="form-hint">号码取自这通电话，全号由后端补齐</div>
      </a-form-item>
      <a-form-item label="姓名">
        <a-input v-model:value="custForm.name" placeholder="可留空" />
      </a-form-item>
      <a-form-item label="公司">
        <a-input v-model:value="custForm.company" placeholder="可留空" />
      </a-form-item>
      <a-form-item label="标签">
        <a-input v-model:value="custForm.tags" placeholder="逗号分隔，例如：老客户,催发票" />
      </a-form-item>
      <a-form-item label="等级">
        <a-radio-group v-model:value="custForm.level">
          <a-radio :value="1">普通</a-radio>
          <a-radio :value="2">重点</a-radio>
          <a-radio :value="3">VIP</a-radio>
        </a-radio-group>
      </a-form-item>
      <a-form-item label="备注">
        <a-textarea v-model:value="custForm.remark" :rows="2" placeholder="客户诉求、忌讳" />
      </a-form-item>
    </a-form>
  </a-modal>

  <a-modal
    v-model:open="transferVisible"
    :title="transferTitle"
    :width="isMobile ? '100%' : '480px'"
    :ok-text="transferMode === 'blind' ? '转接' : transferMode === 'consult' ? '发起咨询' : '邀请入会'"
    :confirm-loading="transferSaving"
    @ok="submitTransfer"
  >
    <a-form layout="vertical">
      <a-form-item :label="transferMode === 'consult' ? '咨询谁' : transferMode === 'conference' ? '邀请谁入会' : '转接给'">
        <a-auto-complete
          v-model:value="transferTarget"
          :options="transferOptions"
          placeholder="分机号或外部号码"
          allow-clear
          @change="transferError = ''"
        />
        <div class="form-hint">可选本租户已绑分机的坐席，也可以直接填外部号码</div>
        <div v-if="transferError" class="form-error">{{ transferError }}</div>
      </a-form-item>
    </a-form>
    <div class="form-hint">{{ transferHint }}</div>
  </a-modal>

  <a-modal
    v-model:open="dialVisible"
    :title="`外呼 · ${dialSeat?.seatNo ?? ''} ${dialSeat?.name ?? ''}`"
    :width="isMobile ? '100%' : '480px'"
    ok-text="呼叫"
    :confirm-loading="dialLoading"
    @ok="submitDial"
  >
    <a-form layout="vertical">
      <a-form-item label="用哪个分机拨" required>
        <a-input :value="dialSeat?.extension ?? ''" disabled />
        <div class="form-hint">坐席话机先振铃，接起后系统再拨通被叫，两边接通才算一通</div>
      </a-form-item>
      <a-form-item label="被叫号码" required>
        <a-input
          v-model:value="dialTarget"
          placeholder="手机号 / 座机号 / 内部分机"
          allow-clear
          @press-enter="submitDial"
          @change="dialError = ''"
        />
        <div v-if="dialError" class="form-error">{{ dialError }}</div>
      </a-form-item>
    </a-form>
  </a-modal>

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
          <a-tooltip :title="mySeatStatusHint">
            <a-radio-group
              :value="mySeat?.status"
              :disabled="!canSwitchMyStatus || myStatusSubmitting"
              size="small"
              @change="onMyStatusChange"
            >
              <a-radio-button :value="1">空闲</a-radio-button>
              <a-radio-button :value="3">小休</a-radio-button>
              <a-radio-button :value="4">话后处理</a-radio-button>
            </a-radio-group>
          </a-tooltip>
          <a-button :loading="loading" @click="fetchBoard()">
            <ReloadOutlined />
            刷新
          </a-button>
        </div>
      </div>
      <div class="hint">每 8 秒自动刷新。签入要求坐席已启用并绑定分机；通话中不允许签出；顶栏「我的状态」可切换空闲 / 小休 / 话后处理，切到小休或话后队列暂停派单。</div>

      <a-table
        v-if="!isMobile"
        :columns="seatColumns"
        :data-source="board.seats"
        :loading="loading"
        :pagination="false"
        row-key="id"
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'status'">
            <div class="seat-status">
              <a-tag :color="liveStatusColor(record) ?? SEAT_STATUS_COLOR[record.status] ?? 'default'">
                {{ liveStatusLabel(record) || record.statusName }}
              </a-tag>
              <a-button
                v-if="record.status === 2 && liveCalls[String(record.id)]?.linkedId"
                type="link"
                size="small"
                class="seat-status__ai"
                @click="openAssistant(record)"
              >
                AI 助手
              </a-button>
            </div>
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
          <template v-else-if="column.key === 'today'">
            <div>已接 {{ record.todayAnswered ?? 0 }} / {{ record.todayCalls ?? 0 }}</div>
            <div class="muted">接通率 {{ pct(record.todayAnswerRate) }} · 通话 {{ formatSeconds(record.todayTalkSeconds) }}</div>
          </template>
          <template v-else-if="column.key === 'action'">
            <div class="action-cell">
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
              <template v-else-if="record.status === 1">
                <a-button
                  type="link"
                  size="small"
                  :loading="actingId === record.id"
                  @click="act(record, 'out')"
                >
                  签出
                </a-button>
                <a-button
                  type="link"
                  size="small"
                  :disabled="!record.extension"
                  @click="openDial(record)"
                >
                  拨号
                </a-button>
              </template>
              <template v-else-if="record.status === 3 || record.status === 4">
                <a-button
                  type="link"
                  size="small"
                  :loading="actingId === record.id"
                  @click="act(record, 'resume')"
                >
                  恢复空闲
                </a-button>
                <a-button
                  type="link"
                  size="small"
                  danger
                  :loading="actingId === record.id"
                  @click="act(record, 'out')"
                >
                  签出
                </a-button>
              </template>
              <template v-else-if="record.status === 2">
                <template v-if="liveStatus(record) === 'CONSULTING'">
                  <a-button type="link" size="small" :disabled="!liveCalls[String(record.id)]?.thirdJoined" :loading="actingId === record.id" @click="actSpecial(record, 'complete')">
                    完成咨询
                  </a-button>
                  <a-button type="link" size="small" danger :loading="actingId === record.id" @click="actCall(record, 'hangup')">
                    挂断
                  </a-button>
                </template>
                <template v-else-if="liveStatus(record) === 'CONFERENCE'">
                  <a-button type="link" size="small" :loading="actingId === record.id" @click="actSpecial(record, 'end')">
                    结束会议
                  </a-button>
                  <a-button type="link" size="small" danger :loading="actingId === record.id" @click="actCall(record, 'hangup')">
                    挂断
                  </a-button>
                </template>
                <template v-else>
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
              </template>
              <a-dropdown trigger="click" placement="bottomRight">
                <a-button type="link" size="small">更多</a-button>
                <template #overlay>
                  <a-menu>
                    <a-menu-item v-if="record.extension" key="profile" @click="openPop(record.id)">资料</a-menu-item>
                    <template v-if="record.status === 2">
                      <a-menu-item v-if="liveStatus(record) !== 'CONSULTING'" key="hold" @click="actCall(record, liveCalls[String(record.id)]?.held ? 'unhold' : 'hold')">
                        {{ liveCalls[String(record.id)]?.held ? '恢复' : '保持' }}
                      </a-menu-item>
                      <a-menu-item v-if="liveStatus(record) !== 'CONSULTING'" key="transfer" @click="openTransfer(record)">转接</a-menu-item>
                      <a-menu-item v-if="liveStatus(record) !== 'CONSULTING'" key="consult" @click="openTransfer(record, 'consult')">咨询转</a-menu-item>
                      <a-menu-item v-if="liveStatus(record) !== 'CONSULTING'" key="conference" @click="openTransfer(record, 'conference')">三方会议</a-menu-item>
                      <a-menu-item v-if="liveStatus(record) === 'CONSULTING'" key="cancelConsult" @click="actSpecial(record, 'cancel')">取消咨询</a-menu-item>
                    </template>
                  </a-menu>
                </template>
              </a-dropdown>
            </div>
          </template>
        </template>
        <template #emptyText>
          <EmptyState description="还没有坐席，先在「坐席与技能」新建坐席并绑定分机，签入后这里才有状态" />
        </template>
      </a-table>

      <MobileCardList v-else :items="board.seats" :loading="loading" empty-description="还没有坐席">
        <template #item="{ item }">
          <div class="seat-card">
            <div class="seat-card__head">
              <div class="seat-card__title">{{ item.name }} · {{ item.seatNo }}</div>
              <a-tag :color="liveStatusColor(item) ?? SEAT_STATUS_COLOR[item.status] ?? 'default'">
                {{ liveStatusLabel(item) || item.statusName }}
              </a-tag>
            </div>
            <div class="seat-card__meta">分机 {{ item.extension || '未绑定' }}</div>
            <div class="seat-card__meta">技能组：{{ item.queues?.length ? item.queues.join('、') : '未加入' }}</div>
            <div class="seat-card__meta">
              今日 {{ item.todayCalls }} 通 / 接听 {{ item.todayAnswered }} / {{ pct(item.todayAnswerRate) }} / {{ formatSeconds(item.todayTalkSeconds) }}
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
              <template v-else-if="item.status === 1">
                <a-button
                  size="small"
                  :loading="actingId === item.id"
                  @click="act(item, 'out')"
                >
                  签出
                </a-button>
                <a-button size="small" :disabled="!item.extension" @click="openDial(item)">拨号</a-button>
              </template>
              <template v-else-if="item.status === 3 || item.status === 4">
                <a-button
                  size="small"
                  :loading="actingId === item.id"
                  @click="act(item, 'resume')"
                >
                  恢复空闲
                </a-button>
                <a-button
                  size="small"
                  danger
                  :loading="actingId === item.id"
                  @click="act(item, 'out')"
                >
                  签出
                </a-button>
              </template>
              <template v-else-if="item.status === 2">
                <template v-if="liveStatus(item) === 'CONSULTING'">
                  <a-button size="small" type="primary" :disabled="!liveCalls[String(item.id)]?.thirdJoined" :loading="actingId === item.id" @click="actSpecial(item, 'complete')">完成咨询</a-button>
                  <a-button size="small" danger :loading="actingId === item.id" @click="actCall(item, 'hangup')">挂断</a-button>
                </template>
                <template v-else-if="liveStatus(item) === 'CONFERENCE'">
                  <a-button size="small" type="primary" :loading="actingId === item.id" @click="actSpecial(item, 'end')">结束会议</a-button>
                  <a-button size="small" danger :loading="actingId === item.id" @click="actCall(item, 'hangup')">挂断</a-button>
                </template>
                <template v-else>
                  <a-button
                    size="small"
                    danger
                    :loading="actingId === item.id"
                    @click="actCall(item, 'hangup')"
                  >
                    挂断
                  </a-button>
                </template>
              </template>
              <a-dropdown trigger="click" placement="bottomRight">
                <a-button size="small">更多</a-button>
                <template #overlay>
                  <a-menu>
                    <a-menu-item v-if="item.extension" key="profile" @click="openPop(item.id)">资料</a-menu-item>
                    <template v-if="item.status === 2">
                      <a-menu-item v-if="liveStatus(item) !== 'CONSULTING'" key="hold" @click="actCall(item, liveCalls[String(item.id)]?.held ? 'unhold' : 'hold')">
                        {{ liveCalls[String(item.id)]?.held ? '恢复' : '保持' }}
                      </a-menu-item>
                      <a-menu-item v-if="liveStatus(item) !== 'CONSULTING'" key="transfer" @click="openTransfer(item)">转接</a-menu-item>
                      <a-menu-item v-if="liveStatus(item) !== 'CONSULTING'" key="consult" @click="openTransfer(item, 'consult')">咨询转</a-menu-item>
                      <a-menu-item v-if="liveStatus(item) !== 'CONSULTING'" key="conference" @click="openTransfer(item, 'conference')">三方会议</a-menu-item>
                      <a-menu-item v-if="liveStatus(item) === 'CONSULTING'" key="cancelConsult" @click="actSpecial(item, 'cancel')">取消咨询</a-menu-item>
                    </template>
                  </a-menu>
                </template>
              </a-dropdown>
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
        <template #emptyText>
          <EmptyState description="还没有技能组队列，先在「坐席与技能」配好技能组，Asterisk 才会报队列状态" />
        </template>
      </a-table>
      <div v-else class="queue-list">
        <EmptyState v-if="!board.queues.length" description="还没有技能组队列" />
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
.pop-phone {
  font-size: var(--xf-font-xl);
  font-weight: 600;
  color: var(--xf-text-1);
}

.pop-customer {
  margin-top: var(--xf-gap-md);
  padding: var(--xf-gap-xs) var(--xf-gap);
  background: var(--xf-bg);
  border-radius: var(--xf-radius-sm);
}

.pop-customer__head {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
}

.pop-customer__name {
  font-size: var(--xf-font-md);
  font-weight: 600;
  color: var(--xf-text-1);
}

.pop-tags {
  margin-top: var(--xf-gap-2xs);
}

.pop-remark {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
}

.pop-stranger {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
}

.form-hint {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.form-error {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-danger);
}

.pop-meta {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.pop-ticket {
  margin-top: var(--xf-gap-md);
}

.pop-stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--xf-gap);
  margin-top: var(--xf-gap-md);
}

.pop-stat {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  padding: var(--xf-gap);
  background: var(--xf-bg);
  border-radius: var(--xf-radius-sm);
}

.pop-stat b {
  font-size: var(--xf-font-md);
  color: var(--xf-text-1);
}

.pop-stat span {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
}

.pop-title {
  margin: var(--xf-gap-md) 0 var(--xf-gap-xs);
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.pop-row {
  display: flex;
  justify-content: space-between;
  gap: var(--xf-gap);
  padding: var(--xf-gap-xs) 0;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
  border-bottom: 1px solid var(--xf-border);
}

.workbench-page {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-md);
}

.seat-status {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
  flex-wrap: wrap;
}

.seat-status__ai {
  padding: 0;
  height: auto;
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

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
}

.toolbar__title {
  font-weight: 600;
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
  flex-wrap: wrap;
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
