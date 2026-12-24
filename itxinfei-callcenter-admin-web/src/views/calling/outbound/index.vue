<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import dayjs from 'dayjs'
import { confirmAction } from '@/utils/confirm'
import { Filter, Upload, Plus, Refresh } from '@element-plus/icons-vue'
import {
  OUTBOUND_CALL_RESULT_OPTIONS,
  OUTBOUND_PHONE_STATUS_OPTIONS,
  OUTBOUND_RECALL_OPTIONS,
  OUTBOUND_START_WAY_OPTIONS,
  OUTBOUND_STATUS_OPTIONS,
  PACING_MIN_SAMPLE,
  PACING_OPTIONS,
  WEEK_OPTIONS,
  addOutboundCallback,
  createOutboundTask,
  finishOutboundTask,
  getOutboundStats,
  getOutboundTask,
  importOutboundPhones,
  listOutboundRoutes,
  listOutboundTrunks,
  pageOutboundPhones,
  pageOutboundTasks,
  pauseOutboundTask,
  removeOutboundPhone,
  removeOutboundTask,
  startOutboundTask,
  updateOutboundTask,
  type OutboundPhone,
  type OutboundPhoneQuery,
  type OutboundRouteOption,
  type OutboundStats,
  type OutboundTask,
  type OutboundTaskSave,
  type OutboundTrunkOption
} from '@/apis/outbound'
import { getErrorMessage } from '@/utils/error'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'
import { OUTBOUND_PHONE_STATUS_COLOR, OUTBOUND_STATUS_COLOR, xfTagType } from '@/consts/status'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：主表收掉「呼出模板/外呼线路/启动方式」，号码表收掉「次数/链路ID」 */
const { isMobile: isNarrowTable } = useViewport(1200)

/* 手机端筛选默认收起，首屏优先露出任务列表 */
const filtersOpen = ref(false)

const loading = ref(false)
/** 接口失败不当作"还没有外呼任务" */
const loadError = ref(false)
const list = ref<OutboundTask[]>([])
const total = ref(0)
const routes = ref<OutboundRouteOption[]>([])
const trunks = ref<OutboundTrunkOption[]>([])

const query = reactive({
  name: '',
  startWay: undefined as number | undefined,
  status: undefined as number | undefined,
  pageNum: 1,
  pageSize: 20
})

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,

}))


const lineOptions = computed(() =>
  trunks.value.map((item) => ({
    label: `${item.name}${item.lineNumber ? `（${item.lineNumber}）` : ''}`,
    value: `trunk_${item.id}`
  }))
)

const hasFilter = computed(
  () => Boolean(query.name.trim()) || query.startWay !== undefined || query.status !== undefined
)

const emptyText = computed(() =>
  loadError.value
    ? '外呼任务暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有外呼任务，换个条件再试'
      : '还没有外呼任务，导入号码就能开始打'
)

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageOutboundTasks({ ...query })
    list.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
  } catch (e) {
    list.value = []
    total.value = 0
    loadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

async function loadOptions() {
  try {
    const [routeRes, trunkRes] = await Promise.all([listOutboundRoutes(), listOutboundTrunks()])
    routes.value = routeRes.data ?? []
    trunks.value = trunkRes.data ?? []
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.name = ''
  query.startWay = undefined
  query.status = undefined
  query.pageNum = 1
  fetchList()
}

function handleTableChange(current = 1, pageSize = 20){
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchList()
}

function statusLabel(status?: number) {
  return OUTBOUND_STATUS_OPTIONS.find((item) => item.value === status)?.label || '未开始'
}

function startWayLabel(value?: number) {
  return OUTBOUND_START_WAY_OPTIONS.find((item) => item.value === value)?.label || '手动启动'
}

/** 后端 LocalDateTime 序列化成 [2026,8,14,11,22,19]，直接塞进表格会渲染成空白 */
function formatTaskTime(value?: string | number[]) {
  if (!value) return '—'
  if (Array.isArray(value)) {
    const [y, mo, d, h, mi] = value
    if (!y) return '—'
    const pad = (n?: number) => String(n ?? 0).padStart(2, '0')
    return `${y}-${pad(mo)}-${pad(d)} ${pad(h)}:${pad(mi)}`
  }
  const text = String(value).replace('T', ' ')
  return text.length >= 16 ? text.slice(0, 16) : text || '—'
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */
const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<string | null>(null)
const timesText = ref('09:00-12:00,13:00-18:00')
const weekendTimesText = ref('')

const form = reactive({
  name: '',
  priorities: 1,
  restSeconds: 0,
  startWay: 1,
  startDate: '',
  weeks: [1, 2, 3, 4, 5] as number[],
  isWeekend: false,
  robotNum: 1,
  pacingEnabled: null as boolean | null,
  agentRouteId: '',
  lineId: '',
  isReCall: false,
  reCallStatus: [1001, 1002, 1017, 1018, 1021, 9999] as number[],
  reCallNum: 3,
  reCallMinutes: 5,
  isDuplicates: true
})

function resetForm() {
  Object.assign(form, {
    name: '',
    priorities: 1,
    restSeconds: 0,
    startWay: 1,
    startDate: '',
    weeks: [1, 2, 3, 4, 5],
    isWeekend: false,
    robotNum: 1,
    pacingEnabled: null as boolean | null,
    agentRouteId: '',
    lineId: '',
    isReCall: false,
    reCallStatus: [1001, 1002, 1017, 1018, 1021, 9999],
    reCallNum: 3,
    reCallMinutes: 5,
    isDuplicates: true
  })
  timesText.value = '09:00-12:00,13:00-18:00'
  weekendTimesText.value = ''
}

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  resetForm()
  formVisible.value = true
}

async function openEdit(record: OutboundTask) {
  if (record.status === 1) {
    message.warning('任务进行中，请先暂停再编辑')
    return
  }
  if (!record.id) return
  formLoading.value = true
  try {
    const res = await getOutboundTask(record.id)
    const detail = res.data
    if (!detail) return
    editingId.value = detail.id
    Object.assign(form, {
      name: detail.name ?? '',
      priorities: detail.priorities ?? 1,
      restSeconds: detail.restSeconds ?? 0,
      startWay: detail.startWay ?? 1,
      startDate: detail.startDate ?? '',
      weeks: detail.weeks ?? [1, 2, 3, 4, 5],
      isWeekend: detail.isWeekend === true,
      robotNum: detail.robotNum ?? 1,
      pacingEnabled: detail.pacingEnabled ?? null,
      agentRouteId: detail.agentRouteId ?? '',
      lineId: detail.lineId ?? '',
      isReCall: detail.isReCall === true,
      reCallStatus: detail.reCallStatus ?? [1001, 1002, 1017, 1018, 1021, 9999],
      reCallNum: detail.reCallNum ?? 3,
      reCallMinutes: detail.reCallMinutes ?? 5,
      isDuplicates: detail.isDuplicates === true
    })
    timesText.value = (detail.times ?? []).map(normalizeRange).join(',')
    weekendTimesText.value = (detail.weekendTimes ?? []).map(normalizeRange).join(',')
    resetFieldErrors()
    formVisible.value = true
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function normalizeRange(text: string) {
  return text.trim().replace(/~/g, '-')
}

function splitTimes(text: string) {
  return text
    .split(/[,，;；\n]+/)
    .map((item) => normalizeRange(item))
    .filter(Boolean)
}

function buildPayload(): OutboundTaskSave | null {
  if (!form.name.trim()) {
    failField('name', '任务名称不能为空')
    return null
  }
  if (!form.agentRouteId) {
    failField('agentRouteId', '请选择呼出模板')
    return null
  }
  if (!form.lineId) {
    failField('lineId', '请选择外呼线路')
    return null
  }
  if (!form.weeks.length) {
    failField('weeks', '请选择拨打星期')
    return null
  }
  if (form.startWay === 2 && !form.startDate) {
    failField('startDate', '定时启动必须填写开始日期')
    return null
  }
  const times = splitTimes(timesText.value)
  if (!times.length) {
    failField('timesText', '拨打时间段不能为空，格式 HH:mm-HH:mm')
    return null
  }
  const weekendTimes = form.isWeekend ? splitTimes(weekendTimesText.value) : []
  if (form.isWeekend && !weekendTimes.length) {
    failField('weekendTimesText', '已开启周末单独设置，请填写周末时间段')
    return null
  }
  if (form.isWeekend && !form.weeks.some((day) => day === 6 || day === 7)) {
    failField('weeks', '已开启周末时段，但拨打星期里没有勾选周六或周日，周末不会外呼')
    return null
  }
  if (form.isReCall && !form.reCallStatus.length) {
    failField('reCallStatus', '开启重呼后必须选择触发重呼的结果')
    return null
  }

  return {
    id: editingId.value ?? undefined,
    name: form.name.trim(),
    priorities: form.priorities,
    restSeconds: form.restSeconds,
    startWay: form.startWay,
    startDate: form.startDate || undefined,
    times,
    weeks: form.weeks,
    isWeekend: form.isWeekend,
    weekendTimes,
    robotNum: form.robotNum,
    // 三态：null=跟随全局配置，true/false=任务级覆盖；undefined 等价于不传
    pacingEnabled: form.pacingEnabled ?? undefined,
    agentRouteId: form.agentRouteId,
    lineId: form.lineId,
    isReCall: form.isReCall,
    reCallStatus: form.isReCall ? form.reCallStatus : [],
    reCallNum: form.isReCall ? form.reCallNum : undefined,
    reCallMinutes: form.isReCall ? form.reCallMinutes : undefined,
    isDuplicates: form.isDuplicates
  }
}

async function submitForm() {
  const payload = buildPayload()
  if (!payload) return
  resetFieldErrors()
  formLoading.value = true
  try {
    if (editingId.value) {
      await updateOutboundTask(payload)
    } else {
      await createOutboundTask(payload)
    }
    message.success(editingId.value ? `已更新任务 ${form.name}` : `已新增任务 ${form.name}`)
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(record: OutboundTask) {
  confirmAction({
    title: '删除外呼任务',
    okText: '删除',
    content: `确认删除「${record.name}」？任务下已导入的号码会一并删除。`,
    okType: 'danger',
    onOk: async () => {
      if (!record.id) return
      try {
        await removeOutboundTask(record.id)
        message.success(`已删除任务 ${record.name}`)
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

async function changeTaskStatus(record: OutboundTask, action: 'start' | 'pause' | 'finish') {
  if (!record.id) return
  const loadingKey = message.info(action === 'start' ? '正在启动…' : action === 'pause' ? '正在暂停…' : '正在结束…')
  try {
    if (action === 'start') await startOutboundTask(record.id)
    if (action === 'pause') await pauseOutboundTask(record.id)
    if (action === 'finish') await finishOutboundTask(record.id)
    loadingKey.close()
    message.success(
      `${action === 'start' ? '已启动' : action === 'pause' ? '已暂停' : '已结束'}任务 ${record.name}`
    )
    fetchList()
  } catch (e) {
    loadingKey.close()
    message.error(getErrorMessage(e))
  }
}

function confirmStart(record: OutboundTask) {
  confirmAction({
    title: '启动外呼任务',
    content: `启动后会对「${record.name}」中未拨打的号码立即发起外呼，坐席线路会真实占用。确认号码与线路配置无误？`,
    okText: '启动',
    onOk: () => changeTaskStatus(record, 'start')
  })
}

function confirmFinish(record: OutboundTask) {
  confirmAction({
    title: '结束任务',
    content: `结束后「${record.name}」未拨打的号码不会继续外呼，需要重新导入号码才能再次启动。确认结束？`,
    okText: '结束',
    onOk: () => changeTaskStatus(record, 'finish')
  })
}

/* ---------------------------- 号码抽屉 ---------------------------- */
const phoneVisible = ref(false)
const phoneLoading = ref(false)
const phoneTask = ref<OutboundTask | null>(null)
const phoneList = ref<OutboundPhone[]>([])
const phoneTotal = ref(0)
const stats = ref<OutboundStats | null>(null)

// ── 预测拨号展示：数据随 stats 接口下发，这里只做格式化，不重复算公式 ──
// 任务级开关优先，未配置（null）才回落全局
const pacingOn = computed(
  () => (stats.value?.taskPacingEnabled ?? stats.value?.pacingEnabled) === true
)
const pacingSourceText = computed(() => {
  if (stats.value?.taskPacingEnabled == null) return '跟随全局'
  return stats.value.taskPacingEnabled ? '本任务开启' : '本任务关闭'
})
const pacingWarmingUp = computed(() => (stats.value?.sampleSize ?? 0) < PACING_MIN_SAMPLE)
const pacingStateText = computed(() => {
  if (!pacingOn.value) return '未启用'
  return pacingWarmingUp.value ? '样本积累中 · 维持配置并发' : '运行中 · 按接通率动态调并发'
})
const pacingRateText = computed(() => {
  const rate = stats.value?.answerRate
  return rate == null ? '—' : `${Math.round(rate * 100)}%`
})
const pacingTalkText = computed(() => {
  const talk = stats.value?.avgTalkSeconds
  return talk == null ? '—' : `${talk} 秒`
})
const pacingPlanText = computed(() => {
  const planned = stats.value?.plannedConcurrency
  const max = stats.value?.robotNum
  if (planned == null) return '—'
  return max == null ? `${planned} 路` : `${planned} / ${max} 路`
})
// 结果分布占比：分母固定为已拨打，未出结果的组也计入
const distPct = (count: number) => {
  const played = stats.value?.played ?? 0
  return played > 0 ? `${Math.round((count / played) * 100)}%` : '—'
}

const importVisible = ref(false)
const importText = ref('')
const importParamsText = ref('')
const importing = ref(false)

const phoneQuery = reactive<OutboundPhoneQuery>({
  phone: '',
  status: undefined,
  callResult: undefined,
  pageNum: 1,
  pageSize: 20
})

const phonePagination = computed(() => ({
  current: phoneQuery.pageNum,
  pageSize: phoneQuery.pageSize,
  total: phoneTotal.value,

}))

async function openPhones(record: OutboundTask) {
  phoneTask.value = record
  phoneVisible.value = true
  importVisible.value = false
  importText.value = ''
  importParamsText.value = ''
  resetFieldErrors()
  phoneQuery.pageNum = 1
  phoneQuery.pageSize = 20
  phoneQuery.phone = ''
  phoneQuery.status = undefined
  phoneQuery.callResult = undefined
  await Promise.all([loadPhones(), loadStats()])
}

async function loadStats() {
  if (!phoneTask.value?.id) return
  try {
    const res = await getOutboundStats(phoneTask.value.id)
    stats.value = res.data ?? null
  } catch (e) {
    stats.value = null
  }
}

async function loadPhones() {
  if (!phoneTask.value?.id) return
  phoneLoading.value = true
  try {
    const res = await pageOutboundPhones(phoneTask.value.id, { ...phoneQuery })
    phoneList.value = res.data?.list ?? []
    phoneTotal.value = res.data?.total ?? 0
  } catch (e) {
    phoneList.value = []
    phoneTotal.value = 0
    message.error(getErrorMessage(e))
  } finally {
    phoneLoading.value = false
  }
}

function searchPhones() {
  phoneQuery.pageNum = 1
  loadPhones()
}

function resetPhoneQuery() {
  phoneQuery.phone = ''
  phoneQuery.status = undefined
  phoneQuery.callResult = undefined
  phoneQuery.pageNum = 1
  loadPhones()
}

function handlePhoneTableChange(current = 1, pageSize = 20){
  phoneQuery.pageNum = current ?? 1
  phoneQuery.pageSize = pageSize ?? 20
  loadPhones()
}

/* ---------------------------- 预约回拨 ---------------------------- */
const callbackVisible = ref(false)
const callbackLoading = ref(false)
const callbackForm = reactive({
  phone: '',
  nextCallTime: '',
  paramsText: ''
})

function openCallback(record: OutboundPhone) {
  if (!phoneTask.value) return
  callbackForm.phone = record.phone
  // 默认约明天上午 10:00，坐席可改；提交前还会校验必须晚于当前时间
  callbackForm.nextCallTime = dayjs().add(1, 'day').hour(10).minute(0).format('YYYY-MM-DD HH:mm')
  callbackForm.paramsText = ''
  resetFieldErrors()
  callbackVisible.value = true
}

function validateCallback() {
  const digits = callbackForm.phone.replace(/\D/g, '')
  if (digits.length < 5 || digits.length > 11) {
    failField('phone', '号码须为 5-11 位数字')
    return false
  }
  if (!callbackForm.nextCallTime) {
    failField('nextCallTime', '请选择预约拨打时间')
    return false
  }
  if (!dayjs(callbackForm.nextCallTime).isValid()) {
    failField('nextCallTime', '预约时间格式不正确')
    return false
  }
  if (!dayjs(callbackForm.nextCallTime).isAfter(dayjs())) {
    failField('nextCallTime', '预约时间必须晚于当前时间')
    return false
  }
  return true
}

async function submitCallback() {
  resetFieldErrors()
  if (!validateCallback()) return
  if (!phoneTask.value?.id) return
  let params: Record<string, unknown> | undefined
  const text = callbackForm.paramsText.trim()
  if (text) {
    try {
      const parsed = JSON.parse(text) as unknown
      if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
        failField('paramsText', '机器人参数必须是 JSON 对象')
        return
      }
      params = parsed as Record<string, unknown>
    } catch {
      failField('paramsText', '机器人参数不是合法 JSON')
      return
    }
  }
  callbackLoading.value = true
  try {
    await addOutboundCallback(phoneTask.value.id, {
      phone: callbackForm.phone.trim(),
      nextCallTime: dayjs(callbackForm.nextCallTime).format('YYYY-MM-DD HH:mm'),
      params
    })
    message.success('已加入预约回拨，到点自动呼出')
    callbackVisible.value = false
    await Promise.all([loadPhones(), loadStats()])
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    callbackLoading.value = false
  }
}

function toggleImport() {
  importVisible.value = !importVisible.value
  if (importVisible.value) resetFieldErrors()
}

async function submitImport() {
  if (!phoneTask.value?.id) return
  resetFieldErrors()
  if (!importText.value.trim()) {
    failField('importText', '请先粘贴号码')
    return
  }
  let params: Record<string, unknown> | null = null
  const text = importParamsText.value.trim()
  if (text) {
    try {
      const parsed = JSON.parse(text) as unknown
      if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
        failField('importParamsText', '共享参数必须是 JSON 对象')
        return
      }
      params = parsed as Record<string, unknown>
    } catch {
      failField('importParamsText', '共享参数不是合法 JSON')
      return
    }
  }
  importing.value = true
  try {
    const res = await importOutboundPhones(phoneTask.value.id, importText.value, params)
    const result = res.data ?? { imported: 0, dncBlocked: 0, duplicateSkipped: 0 }
    if (result.imported > 0) {
      const parts = [`已导入 ${result.imported} 个号码`]
      if (result.dncBlocked > 0) parts.push(`禁呼剔除 ${result.dncBlocked}`)
      if (result.duplicateSkipped > 0) parts.push(`重复跳过 ${result.duplicateSkipped}`)
      message.success(parts.join('，'))
    } else if (result.dncBlocked > 0) {
      message.warning(`未导入：${result.dncBlocked} 个号码命中禁呼名单`)
    } else {
      message.warning('没有新增号码，可能全部与已有号码重复')
    }
    importVisible.value = false
    importText.value = ''
    importParamsText.value = ''
    await Promise.all([loadPhones(), loadStats(), fetchList()])
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    importing.value = false
  }
}

function confirmRemovePhone(phone: OutboundPhone) {
  confirmAction({
    title: '删除号码',
    okText: '删除',
    content: `确认从任务中删除 ${phone.phone}？`,
    okType: 'danger',
    onOk: async () => {
      if (!phoneTask.value?.id) return
      try {
        await removeOutboundPhone(phoneTask.value.id, phone.id)
        message.success(`已删除号码 ${phone.phone}`)
        await Promise.all([loadPhones(), loadStats(), fetchList()])
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function phoneStatusLabel(status?: number) {
  return OUTBOUND_PHONE_STATUS_OPTIONS.find((item) => item.value === status)?.label || '未拨打'
}

function callResultLabel(result?: number) {
  if (result === null || result === undefined) return '—'
  return OUTBOUND_CALL_RESULT_OPTIONS.find((item) => item.value === result)?.label || String(result)
}

onMounted(() => {
  loadOptions()
  fetchList()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <el-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <Filter />
          {{ filtersOpen ? '收起' : '筛选' }}
        </el-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">任务</span>
            <el-input class="xf-w-160" v-model="query.name" clearable placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">启动</span>
            <el-select class="xf-w-120"
 v-model="query.startWay"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in OUTBOUND_START_WAY_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
          <div class="xf-field">
            <span class="xf-field__label">状态</span>
            <el-select class="xf-w-120"
 v-model="query.status"
 clearable
 placeholder="全部"
              
            >
<el-option v-for="(opt, optIdx) in OUTBOUND_STATUS_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
          </div>
        </template>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <Refresh />
          重置
        </el-button>
        <div class="toolbar__right">
          <el-button type="primary" @click="openCreate">
            <Plus />
            新建外呼任务
          </el-button>
        </div>
      </div>

      <el-table v-if="!isMobile" :data="list" v-loading="loading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="name" label="任务名称" width="130" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="状态" width="76">
        <template #default="{ row }">
        <el-tag :type="xfTagType(OUTBOUND_STATUS_COLOR[row.status ?? 0])">{{ statusLabel(row.status) }}</el-tag>
        <div class="sub">{{ startWayLabel(row.startWay) }}</div>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="号码进度" width="110">
        <template #default="{ row }">
        <el-progress
 percentage="row.totalCallNum ? Math.round(((row.playedCallNum ?? 0) / row.totalCallNum) * 100) : 0"
 size="small"
        :show-text="false"
        />
        <span class="sub progress-text">
        {{ row.playedCallNum ?? 0 }}/{{ row.totalCallNum ?? 0 }} · 待呼
        {{ row.waitCallNum ?? 0 }}
        </span>
        <div class="sub">并发 {{ row.robotNum ?? 1 }}</div>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="robotNum" label="并发" width="66" align="right">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="createTime" label="创建时间" width="110">
        <template #default="{ row }">
        {{ formatTaskTime(row.createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="170">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a v-if="row.status === 0" @click="confirmStart(row)">启动</a>
        <a v-else-if="row.status === 1" @click="changeTaskStatus(row, 'pause')">暂停</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="phones" @click="openPhones(row)">号码</el-dropdown-item>
        <el-dropdown-item v-if="row.status === 1" key="finish" @click="confirmFinish(row)">结束</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="name" label="任务名称" width="150" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="状态" width="120">
        <template #default="{ row }">
        <el-tag :type="xfTagType(OUTBOUND_STATUS_COLOR[row.status ?? 0])">{{ statusLabel(row.status) }}</el-tag>
        <div class="sub">{{ startWayLabel(row.startWay) }}</div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="模板/线路" width="170">
        <template #default="{ row }">
        <div>{{ row.routeName || '未选模板' }}</div>
        <div class="sub">{{ row.lineNumber || '未设主叫号' }}<template v-if="row.lineId"> · {{ row.lineId }}</template></div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="号码进度" width="160">
        <template #default="{ row }">
        <el-progress
 percentage="row.totalCallNum ? Math.round(((row.playedCallNum ?? 0) / row.totalCallNum) * 100) : 0"
 size="small"
        :show-text="false"
        />
        <span class="sub progress-text">
        {{ row.playedCallNum ?? 0 }}/{{ row.totalCallNum ?? 0 }} · 待呼
        {{ row.waitCallNum ?? 0 }}
        </span>
        <div class="sub">并发 {{ row.robotNum ?? 1 }}</div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="createTime" label="创建时间" width="124">
        <template #default="{ row }">
        {{ formatTaskTime(row.createTime) }}
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="190">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a v-if="row.status === 0" @click="confirmStart(row)">启动</a>
        <a v-else-if="row.status === 1" @click="changeTaskStatus(row, 'pause')">暂停</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item key="phones" @click="openPhones(row)">号码</el-dropdown-item>
        <el-dropdown-item v-if="row.status === 1" key="finish" @click="confirmFinish(row)">结束</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="emptyText">
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
        <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
        <el-button v-else type="link" @click="openCreate">创建第一个外呼任务</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
      <el-pagination
        :current-page="pagination.current"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        :page-sizes="[10, 20, 50, 100]"
 layout="total, sizes, prev, pager, next"
        @change="handleTableChange"
      />

      <template v-if="isMobile">
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #empty-action>
            <el-button v-if="loadError" type="link" @click="fetchList">重新加载</el-button>
            <el-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</el-button>
            <el-button v-else type="link" @click="openCreate">新建外呼任务</el-button>
          </template>
          <template #item="{ item }">
            <div class="xf-mcard__head">
              <div>
                <div class="xf-mcard__title">{{ item.name }}</div>
                <div class="xf-mcard__sub">{{ item.routeName || '未选模板' }}</div>
              </div>
              <el-tag :type="xfTagType(OUTBOUND_STATUS_COLOR[item.status ?? 0])">{{ statusLabel(item.status) }}</el-tag>
            </div>
            <div class="xf-mcard__rows">
              <div class="xf-mcard__row">
                <label>线路</label>
                <span>{{ item.lineNumber || '未设主叫号' }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>并发</label>
                <span>{{ item.robotNum ?? 0 }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>启动方式</label>
                <span>{{ OUTBOUND_START_WAY_OPTIONS.find((opt) => opt.value === item.startWay)?.label || '手动启动' }}</span>
              </div>
              <div class="xf-mcard__row">
                <label>进度</label>
                <span>已拨 {{ item.playedCallNum ?? 0 }} / {{ item.totalCallNum ?? 0 }}</span>
              </div>
            </div>
            <div class="xf-mcard__actions">
              <a @click="openEdit(item)">编辑</a>
              <a v-if="item.status === 0" @click="confirmStart(item)">启动</a>
              <a v-else-if="item.status === 1" @click="changeTaskStatus(item, 'pause')">暂停</a>
              <el-dropdown trigger="click" placement="top-end">
                <a @click.prevent>更多</a>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item key="phones" @click="openPhones(item)">号码</el-dropdown-item>
                    <el-dropdown-item v-if="item.status === 1" key="finish" @click="confirmFinish(item)">结束</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
              <a class="danger-link" @click="confirmRemove(item)">删除</a>
            </div>
          </template>
        </MobileCardList>
        <MobilePager
          :page-num="query.pageNum"
          :page-size="query.pageSize"
          :total="total"
          @change="handleMobilePage"
        />
      </template>
    </div>

    <el-drawer
 v-model="formVisible"
      :title="editingId ? '编辑外呼任务' : '新建外呼任务'"
      :size="isMobile ? '100%' : 720"
 destroy-on-close
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item
 label="任务名称"
 required
              
              :error="fieldHelp('name')"
            >
              <el-input v-model="form.name" :maxlength="100" placeholder="如 老客户回访" show-word-limit />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="优先级" >
              <el-input-number class="xf-w-full" v-model="form.priorities" :min="1" :max="100" />
            <div class="form-hint">1 最高</div>
</el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="并发机器人">
              <el-input-number class="xf-w-full" v-model="form.robotNum" :min="1" :max="50" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="预测拨号" >
              <el-select
 class="xf-w-full"
 v-model="form.pacingEnabled"
                
              >
<el-option v-for="(opt, optIdx) in PACING_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            <div class="form-hint">按接通率动态调并发</div>
</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="呼出模板"
 required
              
              :error="fieldHelp('agentRouteId')"
            >
              <el-select
 v-model="form.agentRouteId"
 placeholder="选择启用中的呼出流程"
                
              >
<el-option v-for="(opt, optIdx) in routes.map((item) => ({ label: item.routeName, value: item.id }))" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="外呼线路"
 required
              
              :error="fieldHelp('lineId')"
            >
              <el-select
 v-model="form.lineId"
 placeholder="选择启用且支持呼出的线路"
                
              >
<el-option v-for="(opt, optIdx) in lineOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="启动方式">
              <el-radio-group v-model="form.startWay"  >
<el-radio v-for="(opt, optIdx) in OUTBOUND_START_WAY_OPTIONS" :key="optIdx" :value="opt.value">{{ opt.label }}</el-radio>
</el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item
 label="开始日期"
              :required="form.startWay === 2"
              
              :error="fieldHelp('startDate')"
            >
              <el-input v-model="form.startDate" type="date" :disabled="form.startWay !== 2" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="呼叫间隔（秒）" >
              <el-input-number class="xf-w-full" v-model="form.restSeconds" :min="0" :max="3600" />
            <div class="form-hint">同一机器人两次呼叫之间的间隔</div>
</el-form-item>
          </el-col>
        </el-row>

        <el-divider content-position="left">拨打时间</el-divider>
        <el-form-item
 label="工作日拨打时间段"
 required
 
          
          :error="fieldHelp('timesText')"
        >
          <el-input type="textarea"
 v-model="timesText"
            :rows="2"
 placeholder="09:00-12:00,13:00-18:00"
          />
        <div class="form-hint">每段换行或用逗号分隔，格式 HH:mm-HH:mm，不支持跨天</div>
</el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item
 label="拨打星期"
 required
              
              :error="fieldHelp('weeks')"
            >
              <el-checkbox-group v-model="form.weeks"  >
<el-checkbox v-for="(opt, optIdx) in WEEK_OPTIONS" :key="optIdx" :value="opt.value">{{ opt.label }}</el-checkbox>
</el-checkbox-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="周末单独设置">
              <el-switch v-model="form.isWeekend" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item
 v-if="form.isWeekend"
 label="周末拨打时间段"
 required
          
          :error="fieldHelp('weekendTimesText')"
        >
          <el-input type="textarea" v-model="weekendTimesText" :rows="2" placeholder="10:00-12:00,14:00-17:00" />
        </el-form-item>

        <el-divider content-position="left">失败重呼</el-divider>
        <el-row :gutter="16">
          <el-col :span="6">
            <el-form-item label="失败重呼">
              <el-switch v-model="form.isReCall" />
            </el-form-item>
          </el-col>
          <el-col :span="9">
            <el-form-item label="重呼次数">
              <el-input-number class="xf-w-full"
 v-model="form.reCallNum"
                :min="1"
                :max="10"
                :disabled="!form.isReCall"

              />
            </el-form-item>
          </el-col>
          <el-col :span="9">
            <el-form-item label="重呼间隔（分钟）">
              <el-input-number class="xf-w-full"
 v-model="form.reCallMinutes"
                :min="1"
                :max="1440"
                :disabled="!form.isReCall"

              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item
 v-if="form.isReCall"
 label="触发重呼的结果"
 required
          
          :error="fieldHelp('reCallStatus')"
        >
          <el-checkbox-group v-model="form.reCallStatus"  >
<el-checkbox v-for="(opt, optIdx) in OUTBOUND_RECALL_OPTIONS" :key="optIdx" :value="opt.value">{{ opt.label }}</el-checkbox>
</el-checkbox-group>
        </el-form-item>

        <el-form-item label="号码自动去重" >
          <el-switch v-model="form.isDuplicates" />
        <div class="form-hint">开启后重复号码会被跳过；关闭则允许同一号码多次导入</div>
</el-form-item>
      </el-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submitForm">保存</el-button>
        </div>
      </template>
    </el-drawer>

    <el-drawer v-model="phoneVisible" :title="`号码管理 · ${phoneTask?.name || ''}`" :size="isMobile ? '100%' : 720">
      <div class="stats">
        <div class="stat">
          <span class="stat__label">总号码</span>
          <span class="stat__value">{{ stats?.total ?? 0 }}</span>
        </div>
        <div class="stat">
          <span class="stat__label">待拨打</span>
          <span class="stat__value">{{ stats?.wait ?? 0 }}</span>
        </div>
        <div class="stat">
          <span class="stat__label">已拨打</span>
          <span class="stat__value">{{ stats?.played ?? 0 }}</span>
        </div>
        <div class="stat">
          <span class="stat__label">拨打中</span>
          <span class="stat__value">{{ stats?.playing ?? 0 }}</span>
        </div>
      </div>

      <!-- 结果分布：与号码列表按「拨打结果」筛选同源，各计数之和等于已拨打 -->
      <div v-if="stats?.resultDist?.length" class="dist">
        <div class="dist__head">
          <span class="dist__title">拨打结果分布</span>
          <span class="dist__hint">合计 {{ stats.played }} 通</span>
        </div>
        <div class="dist__items">
          <div
 v-for="item in stats.resultDist"
            :key="item.callResult ?? 'unknown'"
 class="dist__item"
          >
            <span class="dist__label">{{ item.callResultName }}</span>
            <span class="dist__value">{{ item.count }}</span>
            <span class="dist__pct">{{ distPct(item.count) }}</span>
          </div>
        </div>
      </div>

      <!-- 预测拨号：开关与样本由调度器同源的 stats 接口下发，样本不足时如实说明而不是显示空数据 -->
      <div class="pacing" :class="{ 'is-off': !pacingOn }">
        <div class="pacing__head">
          <span class="pacing__title">预测拨号</span>
          <span class="pacing__state">{{ pacingStateText }}</span>
        </div>
        <template v-if="pacingOn">
          <div class="pacing__items">
            <div class="pacing__item">
              <span class="pacing__label">样本量</span>
              <span class="pacing__value">{{ stats?.sampleSize ?? 0 }}</span>
            </div>
            <div class="pacing__item">
              <span class="pacing__label">接通率</span>
              <span class="pacing__value">{{ pacingRateText }}</span>
            </div>
            <div class="pacing__item">
              <span class="pacing__label">平均时长</span>
              <span class="pacing__value">{{ pacingTalkText }}</span>
            </div>
            <div class="pacing__item">
              <span class="pacing__label">建议并发</span>
              <span class="pacing__value">{{ pacingPlanText }}</span>
            </div>
          </div>
          <p class="pacing__hint">
            <template v-if="pacingWarmingUp">样本不满 {{ PACING_MIN_SAMPLE }} 通前维持配置并发，攒够后由调度器动态调整。</template>
            <template v-else>按最近一段接通率动态调整并发，上限 {{ stats?.robotNum ?? '—' }} 路；当前 {{ pacingSourceText }}，未配置时跟随全局 itxinfei-callcenter.outbound.pacing.enabled。</template>
          </p>
        </template>
        <p v-else class="pacing__hint">
          当前按任务配置的固定并发 {{ stats?.robotNum ?? '—' }} 路外呼；预测拨号任务级开关：{{ pacingSourceText }}，也可在任务编辑里切换。
        </p>
      </div>

      <div class="toolbar">
        <el-input class="xf-w-150" v-model="phoneQuery.phone" clearable placeholder="号码" />
        <el-select class="xf-w-130"
 v-model="phoneQuery.status"
 clearable
 placeholder="拨打状态"

          
        >
<el-option v-for="(opt, optIdx) in OUTBOUND_PHONE_STATUS_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        <el-select class="xf-w-140"
 v-model="phoneQuery.callResult"
 clearable
 placeholder="拨打结果"

          
        >
<el-option v-for="(opt, optIdx) in OUTBOUND_CALL_RESULT_OPTIONS" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        <el-button type="primary" @click="searchPhones">查询</el-button>
        <el-button @click="resetPhoneQuery">
          <Refresh />
          重置
        </el-button>
        <div class="toolbar__right">
          <el-button
 type="primary"
            :disabled="phoneTask?.status === 1"
            @click="toggleImport"
          >
            <Upload />
            导入号码
          </el-button>
        </div>
      </div>

      <div v-if="importVisible" class="import-panel">
        <el-alert
 v-if="phoneTask?.status === 1"
 type="warning"
 show-icon
 title="任务进行中不能导入号码，请先暂停"
        />
        <el-form label-position="top">
          <el-form-item
 label="号码"
            
            :error="fieldHelp('importText')"
          >
            <el-input type="textarea"
 v-model="importText"
              :rows="4"
 placeholder="一行一个号码，也支持逗号/分号分隔；单次最多 5000 个，支持 5-11 位数字，可带 +86"
            />
          </el-form-item>
          <el-form-item
 label="整批共享参数（可选）"
            
            :error="fieldHelp('importParamsText')"
          >
            <el-input type="textarea"
 v-model="importParamsText"
 class="params"
              :rows="2"
 placeholder='JSON 对象，如 {"play":"您好","userId":"123"}'
            />
          </el-form-item>
        </el-form>
        <div class="import-actions">
          <el-button type="primary" :loading="importing" :disabled="phoneTask?.status === 1" @click="submitImport">
            导入
          </el-button>
          <el-button @click="importVisible = false">取消</el-button>
        </div>
      </div>

      <el-table :data="phoneList" v-loading="phoneLoading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="phone" label="号码" width="120">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="拨打状态" width="90">
        <template #default="{ row }">
        <el-tag :type="xfTagType(OUTBOUND_PHONE_STATUS_COLOR[row.status ?? 0])">{{ phoneStatusLabel(row.status) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="拨打结果" width="100">
        <template #default="{ row }">
        {{ callResultLabel(row.callResult) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="callTime" label="拨打时间" width="130">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="158">
        <template #default="{ row }">
        <el-space>
        <a v-if="row.status === 0" class="danger-link" @click="confirmRemovePhone(row)">删除</a>
        <a v-if="row.status !== 2" @click="openCallback(row)">预约回拨</a>
        <span v-if="row.status === 2" class="sub">拨打中</span>
        </el-space>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="phone" label="号码">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="拨打状态">
        <template #default="{ row }">
        <el-tag :type="xfTagType(OUTBOUND_PHONE_STATUS_COLOR[row.status ?? 0])">{{ phoneStatusLabel(row.status) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="拨打结果">
        <template #default="{ row }">
        {{ callResultLabel(row.callResult) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="count" label="次数" align="right">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="callTime" label="拨打时间">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="linkedId" label="链路ID">
        <template #default="{ row }">
        <span class="mono">{{ row.linkedId || '—' }}</span>
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="158">
        <template #default="{ row }">
        <el-space>
        <a v-if="row.status === 0" class="danger-link" @click="confirmRemovePhone(row)">删除</a>
        <a v-if="row.status !== 2" @click="openCallback(row)">预约回拨</a>
        <span v-if="row.status === 2" class="sub">拨打中</span>
        </el-space>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState description="还没有号码，先导入一批">
        <template #action>
        <el-button type="link" :disabled="phoneTask?.status === 1" @click="toggleImport">导入号码</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
      <el-pagination
        :current-page="phonePagination.current"
        :page-size="phonePagination.pageSize"
        :total="phonePagination.total"
        :page-sizes="[10, 20, 50, 100]"
 layout="total, sizes, prev, pager, next"
        @change="handlePhoneTableChange"
      />
    </el-drawer>

    <!-- 预约回拨 -->
    <el-dialog
 v-model="callbackVisible"
 title="预约回拨"
 width="480px"
 destroy-on-close
      
    >
      <el-alert type="info" show-icon title="到点由调度器自动呼出；同一任务同号码已有未拨打记录时只改约时间。" />
      <el-form label-position="top">
        <el-form-item
 label="客户号码"
 required
          
          :error="fieldHelp('phone')"
        >
          <el-input v-model="callbackForm.phone" clearable :maxlength="20" placeholder="5-11 位数字，可带 +86" />
        </el-form-item>
        <el-form-item
 label="预约拨打时间"
 required
          
          :error="fieldHelp('nextCallTime')"
        >
          <el-date-picker
            class="xf-w-full"
            v-model="callbackForm.nextCallTime"
            type="datetime"
            format="YYYY-MM-DD HH:mm"
            value-format="YYYY-MM-DD HH:mm"
            placeholder="选择客户约定的时间"
          />
          <div class="form-hint">必须晚于当前时间</div>
        </el-form-item>
        <el-form-item
 label="机器人参数（可选）"
          
          :error="fieldHelp('paramsText')"
        >
          <el-input type="textarea"
 v-model="callbackForm.paramsText"
            :rows="3"
 placeholder='JSON 对象，如 {"play":"您好","userId":"123"}'
          />
        </el-form-item>
      </el-form>
    <template #footer>
          <el-button @click="callbackVisible = false">取消</el-button>
          <el-button type="primary" :loading="callbackLoading" @click="submitCallback">保存</el-button>
        </template>
</el-dialog>
  </div>
</template>

<style scoped lang="less">
.sub {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.progress-text {
  display: block;
  white-space: nowrap;
}

.mono {
  font-family: 'SFMono-Regular', Consolas, monospace;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
  word-break: break-all;
}

.danger-link {
  color: var(--xf-danger);
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

.stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-md);
}

.stat {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
  padding: var(--xf-gap-md) var(--xf-gap-md);
  border-radius: var(--xf-radius);
  background: var(--xf-bg);
  border: 1px solid var(--xf-border);
}

.stat__label {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.stat__value {
  color: var(--xf-text-1);
  font-size: var(--xf-font-xl);
  font-weight: 600;
  line-height: 1.2;
}

/* 结果分布：与统计卡片同层的条目区，计数之和恒等于已拨打 */
.dist {
  padding: var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius);
  background: var(--xf-bg);
}

.dist__head {
  display: flex;
  align-items: baseline;
  gap: var(--xf-gap-xs);
  margin-bottom: var(--xf-gap);
}

.dist__title {
  color: var(--xf-text-1);
  font-size: var(--xf-font-sm);
  font-weight: 600;
}

.dist__hint {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.dist__items {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--xf-gap);
}

.dist__item {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.dist__label {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dist__value {
  color: var(--xf-text-1);
  font-size: var(--xf-font-lg);
  font-weight: 600;
  line-height: 1.2;
}

.dist__pct {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

/* 预测拨号：与统计卡片同层的一行说明区，未启用时整块弱化，不摆空数据 */
.pacing {
  padding: var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius);
  background: var(--xf-bg);
}

.pacing.is-off {
  background: transparent;
}

.pacing__head {
  display: flex;
  align-items: baseline;
  gap: var(--xf-gap-xs);
  margin-bottom: var(--xf-gap);
}

.pacing__title {
  color: var(--xf-text-1);
  font-size: var(--xf-font-sm);
  font-weight: 600;
}

.pacing__state {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.pacing__items {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--xf-gap);
}

.pacing__item {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.pacing__label {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.pacing__value {
  color: var(--xf-text-1);
  font-size: var(--xf-font-lg);
  font-weight: 600;
  line-height: 1.2;
}

.pacing__hint {
  margin-top: var(--xf-gap-xs);
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
  line-height: 1.6;
}

@media (max-width: 768px) {
  .pacing__items,
  .dist__items {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.import-panel {
  padding: var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
  border-radius: var(--xf-radius);
  background: var(--xf-bg);
  border: 1px solid var(--xf-border);

  .params {
    margin-top: var(--xf-gap-xs);
  }
}

.import-actions {
  display: flex;
  gap: var(--xf-gap);
  margin-top: var(--xf-gap);
}
</style>