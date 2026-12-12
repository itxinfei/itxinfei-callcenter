<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { FilterOutlined, PlusOutlined, ReloadOutlined } from '@ant-design/icons-vue'
import dayjs, { type Dayjs } from 'dayjs'
import {
  changeShiftEnabled,
  createSeatSchedule,
  createShift,
  isCrossDay,
  listEnabledShifts,
  pageSeatSchedules,
  pageShifts,
  removeSeatSchedule,
  removeShift,
  updateSeatSchedule,
  updateShift,
  type CallShift,
  type SeatScheduleRow
} from '@/apis/seatSchedule'
import { pageSeats, type Seat } from '@/apis/seat'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'
import { useFieldErrors } from '@/composables/useFieldErrors'

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const { isMobile } = useViewport()
/** 1200 以下内容区收窄：表格收掉「备注」，只保留定位一条排班需要的字段 */
const { isMobile: isNarrowTable } = useViewport(1200)

const activeTab = ref<'schedule' | 'shift'>('schedule')
/** 班次列表切到该 Tab 才拉，首屏不浪费一次请求 */
function onTabChange(key: string) {
  if (key === 'shift') fetchShiftList()
}

// ---------------- 选项数据 ----------------

const seatOptions = ref<Seat[]>([])
const enabledShiftOptions = ref<CallShift[]>([])

async function loadOptions() {
  try {
    const [seats, shifts] = await Promise.all([
      pageSeats({ pageNum: 1, pageSize: 200 }),
      listEnabledShifts()
    ])
    seatOptions.value = seats.data?.list ?? []
    enabledShiftOptions.value = shifts.data ?? []
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

const seatSelectOptions = computed(() =>
  seatOptions.value.map((seat) => ({
    value: seat.id,
    label: `${seat.name}（${seat.seatNo}）`
  }))
)

const shiftSelectOptions = computed(() =>
  enabledShiftOptions.value.map((shift) => ({
    value: shift.id,
    label: `${shift.name} ${shift.startTime}-${shift.endTime}${
      isCrossDay(shift.startTime, shift.endTime) ? '（次日）' : ''
    }`
  }))
)

function seatLabel(record: SeatScheduleRow): string {
  return record.seatName || String(record.seatId)
}

function seatSub(record: SeatScheduleRow): string {
  return [record.seatNo, record.extension].filter(Boolean).join(' · ') || '—'
}

// ---------------- 排班表 ----------------

const scheduleLoading = ref(false)
/** 接口失败不当作「还没有排班」 */
const scheduleError = ref(false)
const scheduleList = ref<SeatScheduleRow[]>([])
const scheduleTotal = ref(0)
const scheduleFiltersOpen = ref(false)
const scheduleQuery = reactive({
  workDateStart: '',
  workDateEnd: '',
  seatId: undefined as Id | undefined,
  shiftId: undefined as Id | undefined,
  pageNum: 1,
  pageSize: 20
})
const scheduleDateRange = ref<[Dayjs, Dayjs] | undefined>(undefined)

const scheduleColumns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '排班日期', dataIndex: 'workDate', width: 110 },
        { title: '坐席', key: 'seat', width: 160 },
        { title: '班次', key: 'shift', width: 120, ellipsis: true },
        { title: '时段', key: 'time', width: 150 },
        { title: '操作', key: 'action', width: 100 }
      ]
    : [
        { title: '排班日期', dataIndex: 'workDate', width: 118 },
        { title: '坐席', key: 'seat', width: 190 },
        { title: '班次', key: 'shift', width: 140, ellipsis: true },
        { title: '时段', key: 'time', width: 160 },
        { title: '备注', dataIndex: 'remark', ellipsis: true },
        { title: '操作', key: 'action', width: 110 }
      ]
)

const schedulePagination = computed(() => ({
  current: scheduleQuery.pageNum,
  pageSize: scheduleQuery.pageSize,
  total: scheduleTotal.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

const hasScheduleFilter = computed(
  () =>
    Boolean(scheduleQuery.workDateStart || scheduleQuery.workDateEnd) ||
    scheduleQuery.seatId !== undefined ||
    scheduleQuery.shiftId !== undefined
)

const scheduleEmptyText = computed(() =>
  scheduleError.value
    ? '排班列表暂时取不到，稍后重试'
    : hasScheduleFilter.value
      ? '这些条件下没有排班，换个条件再试'
      : '还没有排班，先在「班次管理」建班次，再回来排班'
)

async function fetchScheduleList() {
  scheduleLoading.value = true
  scheduleError.value = false
  try {
    const res = await pageSeatSchedules({ ...scheduleQuery })
    scheduleList.value = res.data?.list ?? []
    scheduleTotal.value = res.data?.total ?? 0
  } catch (e) {
    scheduleList.value = []
    scheduleTotal.value = 0
    scheduleError.value = true
    message.error(getErrorMessage(e))
  } finally {
    scheduleLoading.value = false
  }
}

function searchSchedule() {
  scheduleQuery.workDateStart = scheduleDateRange.value?.[0]?.format('YYYY-MM-DD') ?? ''
  scheduleQuery.workDateEnd = scheduleDateRange.value?.[1]?.format('YYYY-MM-DD') ?? ''
  scheduleQuery.pageNum = 1
  fetchScheduleList()
}

function resetScheduleQuery() {
  scheduleQuery.workDateStart = ''
  scheduleQuery.workDateEnd = ''
  scheduleQuery.seatId = undefined
  scheduleQuery.shiftId = undefined
  scheduleQuery.pageNum = 1
  scheduleDateRange.value = undefined
  fetchScheduleList()
}

function onScheduleTableChange(page: { current?: number; pageSize?: number }) {
  scheduleQuery.pageNum = page.current ?? 1
  scheduleQuery.pageSize = page.pageSize ?? 20
  fetchScheduleList()
}

function handleSchedulePage(page: number) {
  scheduleQuery.pageNum = page
  fetchScheduleList()
}

// ---------------- 排班表单 ----------------

const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | null>(null)
const form = reactive({
  seatId: undefined as Id | undefined,
  shiftId: undefined as Id | undefined,
  remark: ''
})
const workDay = ref<Dayjs | undefined>(undefined)

function openCreate() {
  editingId.value = null
  resetFieldErrors()
  form.seatId = undefined
  form.shiftId = undefined
  form.remark = ''
  workDay.value = undefined
  formVisible.value = true
}

function openEdit(record: SeatScheduleRow) {
  resetFieldErrors()
  editingId.value = record.id ?? null
  form.seatId = record.seatId
  form.shiftId = record.shiftId
  form.remark = record.remark ?? ''
  const parsed = record.workDate ? dayjs(`${record.workDate.trim()} 00:00:00`) : undefined
  workDay.value = parsed && parsed.isValid() ? parsed : undefined
  formVisible.value = true
}

async function submit() {
  if (form.seatId === undefined) return failField('seatId', '请选择坐席')
  if (form.shiftId === undefined) return failField('shiftId', '请选择班次')
  if (!workDay.value || !workDay.value.isValid()) return failField('workDay', '请选择排班日期')
  resetFieldErrors()

  const payload: SeatScheduleRow = {
    seatId: form.seatId,
    shiftId: form.shiftId,
    workDate: workDay.value.format('YYYY-MM-DD'),
    remark: form.remark?.trim() || undefined
  }
  formLoading.value = true
  try {
    if (editingId.value) {
      await updateSeatSchedule({ ...payload, id: editingId.value })
    } else {
      await createSeatSchedule(payload)
    }
    message.success('排班已保存')
    formVisible.value = false
    fetchScheduleList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(record: SeatScheduleRow) {
  confirmAction({
    title: '删除排班',
    okText: '删除',
    content: `确认删除「${seatLabel(record)}」在 ${record.workDate} 的排班？`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeSeatSchedule(record.id as Id)
        message.success('排班已删除')
        fetchScheduleList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

// ---------------- 班次管理 ----------------

const shiftLoading = ref(false)
const shiftError = ref(false)
const shiftList = ref<CallShift[]>([])
const shiftTotal = ref(0)
const shiftFiltersOpen = ref(false)
const shiftQuery = reactive({
  name: '',
  enabled: undefined as boolean | undefined,
  pageNum: 1,
  pageSize: 20
})

const shiftColumns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '班次名称', dataIndex: 'name', width: 140, ellipsis: true },
        { title: '时段', key: 'time', width: 170 },
        { title: '启用', key: 'enabled', width: 70 },
        { title: '操作', key: 'action', width: 110 }
      ]
    : [
        { title: '班次名称', dataIndex: 'name', width: 160, ellipsis: true },
        { title: '时段', key: 'time', width: 190 },
        { title: '备注', dataIndex: 'remark', ellipsis: true },
        { title: '启用', key: 'enabled', width: 80 },
        { title: '操作', key: 'action', width: 120 }
      ]
)

const shiftPagination = computed(() => ({
  current: shiftQuery.pageNum,
  pageSize: shiftQuery.pageSize,
  total: shiftTotal.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

const hasShiftFilter = computed(
  () => Boolean(shiftQuery.name.trim()) || shiftQuery.enabled !== undefined
)

const shiftEmptyText = computed(() =>
  shiftError.value
    ? '班次列表暂时取不到，稍后重试'
    : hasShiftFilter.value
      ? '这些条件下没有班次，换个条件再试'
      : '还没有班次，先建一个班次模板再排班'
)

async function fetchShiftList() {
  shiftLoading.value = true
  shiftError.value = false
  try {
    const res = await pageShifts({ ...shiftQuery })
    shiftList.value = res.data?.list ?? []
    shiftTotal.value = res.data?.total ?? 0
  } catch (e) {
    shiftList.value = []
    shiftTotal.value = 0
    shiftError.value = true
    message.error(getErrorMessage(e))
  } finally {
    shiftLoading.value = false
  }
}

function searchShifts() {
  shiftQuery.pageNum = 1
  fetchShiftList()
}

function resetShiftQuery() {
  shiftQuery.name = ''
  shiftQuery.enabled = undefined
  shiftQuery.pageNum = 1
  fetchShiftList()
}

function onShiftTableChange(page: { current?: number; pageSize?: number }) {
  shiftQuery.pageNum = page.current ?? 1
  shiftQuery.pageSize = page.pageSize ?? 20
  fetchShiftList()
}

function handleShiftPage(page: number) {
  shiftQuery.pageNum = page
  fetchShiftList()
}

function shiftTimeText(record: CallShift): string {
  return `${record.startTime || '—'} - ${record.endTime || '—'}${
    isCrossDay(record.startTime, record.endTime) ? '（次日）' : ''
  }`
}

const switchLoading = ref<Id | undefined>(undefined)

async function toggleShift(record: CallShift, enabled: boolean) {
  if (!record.id) return
  const id = record.id
  switchLoading.value = id
  const prev = record.enabled !== false
  record.enabled = enabled
  try {
    const res = await changeShiftEnabled(id, enabled)
    if (res.data === false) {
      message.warning('切换未生效，已刷新列表')
      await fetchShiftList()
      return
    }
    message.success(enabled ? '班次已启用' : '班次已停用')
    // 停用后不能新排，选项同步收紧
    if (enabled) {
      await loadOptions()
    } else {
      enabledShiftOptions.value = enabledShiftOptions.value.filter((item) => item.id !== id)
    }
  } catch (e) {
    record.enabled = prev
    message.error(getErrorMessage(e))
  } finally {
    switchLoading.value = undefined
  }
}

function confirmRemoveShift(record: CallShift) {
  confirmAction({
    title: '删除班次',
    okText: '删除',
    content: `确认删除「${record.name}」？仍被排班引用时后端会拒绝删除。`,
    okType: 'danger',
    onOk: async () => {
      try {
        await removeShift(record.id as Id)
        message.success('班次已删除')
        fetchShiftList()
        loadOptions()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

// ---------------- 班次表单 ----------------

const shiftFormVisible = ref(false)
const shiftFormLoading = ref(false)
const shiftEditingId = ref<Id | null>(null)
const shiftForm = reactive({
  name: '',
  remark: '',
  enabled: true
})
const startTimeValue = ref<Dayjs | undefined>(undefined)
const endTimeValue = ref<Dayjs | undefined>(undefined)

/** 后端可能返回 HH:mm 或 HH:mm:ss，不能直接用固定格式硬解析 */
function parseLocalTime(value?: string): Dayjs | undefined {
  if (!value) return undefined
  const matched = value.trim().match(/^(\d{1,2}):(\d{2})(?::(\d{2}))?$/)
  if (!matched) return undefined
  const hour = Number(matched[1])
  const minute = Number(matched[2])
  const second = Number(matched[3] ?? 0)
  if (hour > 23 || minute > 59 || second > 59) return undefined
  return dayjs().hour(hour).minute(minute).second(second).millisecond(0)
}

function openShiftCreate() {
  shiftEditingId.value = null
  resetFieldErrors()
  shiftForm.name = ''
  shiftForm.remark = ''
  shiftForm.enabled = true
  startTimeValue.value = undefined
  endTimeValue.value = undefined
  shiftFormVisible.value = true
}

function openShiftEdit(record: CallShift) {
  resetFieldErrors()
  shiftEditingId.value = record.id ?? null
  shiftForm.name = record.name
  shiftForm.remark = record.remark ?? ''
  shiftForm.enabled = record.enabled !== false
  startTimeValue.value = parseLocalTime(record.startTime)
  endTimeValue.value = parseLocalTime(record.endTime)
  shiftFormVisible.value = true
}

async function submitShift() {
  if (!shiftForm.name?.trim()) return failField('name', '班次名称不能为空')
  if (!startTimeValue.value || !startTimeValue.value.isValid()) {
    return failField('startTime', '请选择开始时间')
  }
  if (!endTimeValue.value || !endTimeValue.value.isValid()) {
    return failField('endTime', '请选择结束时间')
  }
  const startTime = startTimeValue.value.format('HH:mm:ss')
  const endTime = endTimeValue.value.format('HH:mm:ss')
  if (startTime === endTime) return failField('endTime', '开始时间与结束时间不能相同')
  resetFieldErrors()

  const payload: CallShift = {
    name: shiftForm.name.trim(),
    startTime,
    endTime,
    remark: shiftForm.remark?.trim() || undefined,
    enabled: shiftForm.enabled
  }
  shiftFormLoading.value = true
  try {
    if (shiftEditingId.value) {
      await updateShift({ ...payload, id: shiftEditingId.value })
    } else {
      await createShift(payload)
    }
    message.success('班次已保存')
    shiftFormVisible.value = false
    fetchShiftList()
    loadOptions()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    shiftFormLoading.value = false
  }
}

onMounted(() => {
  loadOptions()
  fetchScheduleList()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <a-tabs v-model:activeKey="activeTab" @change="onTabChange">
        <a-tab-pane key="schedule" tab="排班表">
          <div class="toolbar">
            <a-button v-if="isMobile" @click="scheduleFiltersOpen = !scheduleFiltersOpen">
              <FilterOutlined />
              {{ scheduleFiltersOpen ? '收起' : '筛选' }}
            </a-button>
            <template v-if="!isMobile || scheduleFiltersOpen">
              <div class="xf-field">
                <span class="xf-field__label">日期</span>
                <a-range-picker
                  class="xf-w-240"
                  v-model:value="scheduleDateRange"
                  :allow-clear="true"
                />
              </div>
              <div class="xf-field">
                <span class="xf-field__label">坐席</span>
                <a-select
                  class="xf-w-180"
                  v-model:value="scheduleQuery.seatId"
                  allow-clear
                  show-search
                  option-filter-prop="label"
                  placeholder="全部"
                  :options="seatSelectOptions"
                />
              </div>
              <div class="xf-field">
                <span class="xf-field__label">班次</span>
                <a-select
                  class="xf-w-180"
                  v-model:value="scheduleQuery.shiftId"
                  allow-clear
                  show-search
                  option-filter-prop="label"
                  placeholder="全部"
                  :options="shiftSelectOptions"
                />
              </div>
            </template>
            <a-button type="primary" @click="searchSchedule">查询</a-button>
            <a-button v-if="!isMobile || scheduleFiltersOpen" @click="resetScheduleQuery">
              <ReloadOutlined />
              重置
            </a-button>
            <div class="toolbar__right">
              <a-button type="primary" @click="openCreate">
                <PlusOutlined />
                {{ isMobile ? '新建' : '新建排班' }}
              </a-button>
            </div>
          </div>

          <a-alert
            type="info"
            show-icon
            closable
            close-text="关闭"
            message="同一坐席同一天只能有一条排班，重复提交会被拒绝。班次停用后不能再用于新排班，已排的班次保留展示。"
            class="xf-mb-md"
          />

          <a-table
            v-if="!isMobile"
            :columns="scheduleColumns"
            :data-source="scheduleList"
            :loading="scheduleLoading"
            :pagination="schedulePagination"
            row-key="id"
            size="small"
            @change="onScheduleTableChange"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'seat'">
                <div class="seat-cell">
                  <span class="seat-cell__name">{{ seatLabel(record) }}</span>
                  <span class="seat-cell__sub">{{ seatSub(record) }}</span>
                </div>
              </template>
              <template v-else-if="column.key === 'shift'">
                {{ record.shiftName || '—' }}
              </template>
              <template v-else-if="column.key === 'time'">
                {{ record.startTime || '—' }} - {{ record.endTime || '—' }}
                <a-tag v-if="isCrossDay(record.startTime, record.endTime)" class="xf-ml-xs">
                  次日
                </a-tag>
              </template>
              <template v-else-if="column.key === 'action'">
                <div class="action-cell">
                  <a @click="openEdit(record)">编辑</a>
                  <a class="danger-link" @click="confirmRemove(record)">删除</a>
                </div>
              </template>
            </template>
            <template #emptyText>
              <EmptyState :description="scheduleEmptyText">
                <template #action>
                  <a-button v-if="scheduleError" type="link" @click="fetchScheduleList">
                    重新加载
                  </a-button>
                  <a-button v-else-if="hasScheduleFilter" type="link" @click="resetScheduleQuery">
                    清空筛选
                  </a-button>
                  <a-button v-else type="primary" @click="openCreate">新建排班</a-button>
                </template>
              </EmptyState>
            </template>
          </a-table>

          <template v-else>
            <MobileCardList
              :items="scheduleList"
              :loading="scheduleLoading"
              :empty-description="scheduleEmptyText"
            >
              <template #empty-action>
                <a-button v-if="scheduleError" type="link" @click="fetchScheduleList">
                  重新加载
                </a-button>
                <a-button v-else-if="hasScheduleFilter" type="link" @click="resetScheduleQuery">
                  清空筛选
                </a-button>
                <a-button v-else type="primary" @click="openCreate">新建排班</a-button>
              </template>
              <template #item="{ item }">
                <div class="xf-mcard__head">
                  <div>
                    <div class="xf-mcard__title">{{ seatLabel(item) }}</div>
                    <div class="xf-mcard__sub">
                      {{ item.shiftName || '—' }} · {{ item.startTime || '—' }} -
                      {{ item.endTime || '—' }}
                    </div>
                  </div>
                  <a-tag>{{ item.workDate }}</a-tag>
                </div>
                <div class="xf-mcard__rows">
                  <div class="xf-mcard__row">
                    <label>工号</label>
                    <span>{{ seatSub(item) }}</span>
                  </div>
                  <div v-if="item.remark" class="xf-mcard__row xf-mcard__row--full">
                    <label>备注</label>
                    <span>{{ item.remark }}</span>
                  </div>
                </div>
                <div class="xf-mcard__actions">
                  <a @click="openEdit(item)">编辑</a>
                  <a class="danger-link" @click="confirmRemove(item)">删除</a>
                </div>
              </template>
            </MobileCardList>
            <MobilePager
              :page-num="scheduleQuery.pageNum"
              :page-size="scheduleQuery.pageSize"
              :total="scheduleTotal"
              @change="handleSchedulePage"
            />
          </template>
        </a-tab-pane>

        <a-tab-pane key="shift" tab="班次管理">
          <div class="toolbar">
            <a-button v-if="isMobile" @click="shiftFiltersOpen = !shiftFiltersOpen">
              <FilterOutlined />
              {{ shiftFiltersOpen ? '收起' : '筛选' }}
            </a-button>
            <template v-if="!isMobile || shiftFiltersOpen">
              <div class="xf-field">
                <span class="xf-field__label">班次名称</span>
                <a-input
                  class="xf-w-180"
                  v-model:value="shiftQuery.name"
                  allow-clear
                  placeholder="全部"
                />
              </div>
              <div class="xf-field">
                <span class="xf-field__label">启用</span>
                <a-select
                  class="xf-w-130"
                  v-model:value="shiftQuery.enabled"
                  allow-clear
                  placeholder="全部"
                  :options="[
                    { label: '启用', value: true },
                    { label: '停用', value: false }
                  ]"
                />
              </div>
            </template>
            <a-button type="primary" @click="searchShifts">查询</a-button>
            <a-button v-if="!isMobile || shiftFiltersOpen" @click="resetShiftQuery">
              <ReloadOutlined />
              重置
            </a-button>
            <div class="toolbar__right">
              <a-button type="primary" @click="openShiftCreate">
                <PlusOutlined />
                {{ isMobile ? '新建' : '新建班次' }}
              </a-button>
            </div>
          </div>

          <a-table
            v-if="!isMobile"
            :columns="shiftColumns"
            :data-source="shiftList"
            :loading="shiftLoading"
            :pagination="shiftPagination"
            row-key="id"
            size="small"
            @change="onShiftTableChange"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'time'">
                {{ shiftTimeText(record) }}
              </template>
              <template v-else-if="column.key === 'enabled'">
                <a-switch
                  :checked="record.enabled !== false"
                  size="small"
                  :loading="switchLoading === record.id"
                  @change="(checked: boolean) => toggleShift(record, checked)"
                />
              </template>
              <template v-else-if="column.key === 'action'">
                <div class="action-cell">
                  <a @click="openShiftEdit(record)">编辑</a>
                  <a class="danger-link" @click="confirmRemoveShift(record)">删除</a>
                </div>
              </template>
            </template>
            <template #emptyText>
              <EmptyState :description="shiftEmptyText">
                <template #action>
                  <a-button v-if="shiftError" type="link" @click="fetchShiftList">
                    重新加载
                  </a-button>
                  <a-button v-else-if="hasShiftFilter" type="link" @click="resetShiftQuery">
                    清空筛选
                  </a-button>
                  <a-button v-else type="primary" @click="openShiftCreate">新建班次</a-button>
                </template>
              </EmptyState>
            </template>
          </a-table>

          <template v-else>
            <MobileCardList
              :items="shiftList"
              :loading="shiftLoading"
              :empty-description="shiftEmptyText"
            >
              <template #empty-action>
                <a-button v-if="shiftError" type="link" @click="fetchShiftList">
                  重新加载
                </a-button>
                <a-button v-else-if="hasShiftFilter" type="link" @click="resetShiftQuery">
                  清空筛选
                </a-button>
                <a-button v-else type="primary" @click="openShiftCreate">新建班次</a-button>
              </template>
              <template #item="{ item }">
                <div class="xf-mcard__head">
                  <div>
                    <div class="xf-mcard__title">{{ item.name }}</div>
                    <div class="xf-mcard__sub">{{ shiftTimeText(item) }}</div>
                  </div>
                  <a-switch
                    :checked="item.enabled !== false"
                    size="small"
                    :loading="switchLoading === item.id"
                    @change="(checked: boolean) => toggleShift(item, checked)"
                  />
                </div>
                <div v-if="item.remark" class="xf-mcard__rows">
                  <div class="xf-mcard__row xf-mcard__row--full">
                    <label>备注</label>
                    <span>{{ item.remark }}</span>
                  </div>
                </div>
                <div class="xf-mcard__actions">
                  <a @click="openShiftEdit(item)">编辑</a>
                  <a class="danger-link" @click="confirmRemoveShift(item)">删除</a>
                </div>
              </template>
            </MobileCardList>
            <MobilePager
              :page-num="shiftQuery.pageNum"
              :page-size="shiftQuery.pageSize"
              :total="shiftTotal"
              @change="handleShiftPage"
            />
          </template>
        </a-tab-pane>
      </a-tabs>
    </div>

    <a-modal
      v-model:open="formVisible"
      :title="editingId ? '编辑排班' : '新建排班'"
      :confirm-loading="formLoading"
      width="560"
      ok-text="保存"
      @ok="submit"
    >
      <a-form layout="vertical">
        <a-form-item
          label="坐席"
          required
          :validate-status="fieldStatus('seatId')"
          :help="fieldHelp('seatId')"
        >
          <a-select
            v-model:value="form.seatId"
            show-search
            option-filter-prop="label"
            placeholder="选择坐席"
            :options="seatSelectOptions"
          />
        </a-form-item>
        <a-form-item
          label="班次"
          required
          :validate-status="fieldStatus('shiftId')"
          :help="fieldHelp('shiftId')"
        >
          <a-select
            v-model:value="form.shiftId"
            show-search
            option-filter-prop="label"
            placeholder="选择班次（仅启用中的班次）"
            :options="shiftSelectOptions"
          />
        </a-form-item>
        <a-form-item
          label="排班日期"
          required
          :validate-status="fieldStatus('workDay')"
          :help="fieldHelp('workDay')"
        >
          <a-date-picker class="xf-w-full" v-model:value="workDay" />
        </a-form-item>
        <a-form-item label="备注">
          <a-input v-model:value="form.remark" placeholder="可空" />
        </a-form-item>
      </a-form>
    </a-modal>

    <a-modal
      v-model:open="shiftFormVisible"
      :title="shiftEditingId ? '编辑班次' : '新建班次'"
      :confirm-loading="shiftFormLoading"
      width="560"
      ok-text="保存"
      @ok="submitShift"
    >
      <a-form layout="vertical">
        <a-form-item
          label="班次名称"
          required
          :validate-status="fieldStatus('name')"
          :help="fieldHelp('name')"
        >
          <a-input v-model:value="shiftForm.name" placeholder="如 早班 / 晚班 / 夜班" />
        </a-form-item>
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item
              label="开始时间"
              required
              :validate-status="fieldStatus('startTime')"
              :help="fieldHelp('startTime')"
            >
              <a-time-picker
                class="xf-w-full"
                v-model:value="startTimeValue"
                format="HH:mm"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item
              label="结束时间"
              required
              :validate-status="fieldStatus('endTime')"
              :help="fieldHelp('endTime')"
            >
              <a-time-picker
                class="xf-w-full"
                v-model:value="endTimeValue"
                format="HH:mm"
              />
            </a-form-item>
          </a-col>
        </a-row>
        <a-form-item label="备注">
          <a-input v-model:value="shiftForm.remark" placeholder="可空" />
        </a-form-item>
        <a-form-item label="启用">
          <a-switch v-model:checked="shiftForm.enabled" />
        </a-form-item>
        <a-alert
          v-if="isCrossDay(startTimeValue?.format('HH:mm:ss'), endTimeValue?.format('HH:mm:ss'))"
          type="info"
          show-icon
          message="结束时间早于开始时间，将按跨天处理（如 22:00-06:00 表示到次日早上）。"
        />
      </a-form>
    </a-modal>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

.danger-link {
  color: var(--xf-danger);
}

.seat-cell {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);

  &__name {
    color: var(--xf-text-1);
  }

  &__sub {
    font-size: var(--xf-font-xs);
    color: var(--xf-text-3);
  }
}
</style>
