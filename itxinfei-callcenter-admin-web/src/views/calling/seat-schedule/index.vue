<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Filter, Plus, Refresh } from '@element-plus/icons-vue'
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
const scheduleDateRange = ref<[string, string] | undefined>(undefined)


const schedulePagination = computed(() => ({
  current: scheduleQuery.pageNum,
  pageSize: scheduleQuery.pageSize,
  total: scheduleTotal.value,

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
  scheduleQuery.workDateStart = scheduleDateRange.value?.[0] ?? ''
  scheduleQuery.workDateEnd = scheduleDateRange.value?.[1] ?? ''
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

function onScheduleTableChange(current = 1, pageSize = 20){
  scheduleQuery.pageNum = current ?? 1
  scheduleQuery.pageSize = pageSize ?? 20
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
const workDay = ref<string | undefined>(undefined)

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
  workDay.value = record.workDate ? record.workDate.trim().slice(0, 10) : undefined
  formVisible.value = true
}

async function submit() {
  if (form.seatId === undefined) return failField('seatId', '请选择坐席')
  if (form.shiftId === undefined) return failField('shiftId', '请选择班次')
  if (!workDay.value) return failField('workDay', '请选择排班日期')
  resetFieldErrors()

  const payload: SeatScheduleRow = {
    seatId: form.seatId,
    shiftId: form.shiftId,
    workDate: workDay.value,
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


const shiftPagination = computed(() => ({
  current: shiftQuery.pageNum,
  pageSize: shiftQuery.pageSize,
  total: shiftTotal.value,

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

function onShiftTableChange(current = 1, pageSize = 20){
  shiftQuery.pageNum = current ?? 1
  shiftQuery.pageSize = pageSize ?? 20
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
const startTimeValue = ref<string | undefined>(undefined)
const endTimeValue = ref<string | undefined>(undefined)

/** 后端可能返回 HH:mm 或 HH:mm:ss，统一成组件认的 HH:mm:ss */
function parseLocalTime(value?: string): string | undefined {
  if (!value) return undefined
  const matched = value.trim().match(/^(\d{1,2}):(\d{2})(?::(\d{2}))?$/)
  if (!matched) return undefined
  const hour = Number(matched[1])
  const minute = Number(matched[2])
  const second = Number(matched[3] ?? 0)
  if (hour > 23 || minute > 59 || second > 59) return undefined
  return `${String(hour).padStart(2, '0')}:${String(minute).padStart(2, '0')}:${String(second).padStart(2, '0')}`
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
  if (!startTimeValue.value) {
    return failField('startTime', '请选择开始时间')
  }
  if (!endTimeValue.value) {
    return failField('endTime', '请选择结束时间')
  }
  const startTime = startTimeValue.value
  const endTime = endTimeValue.value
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
      <el-tabs v-model="activeTab" @change="onTabChange">
        <el-tab-pane name="schedule" label="排班表">
          <div class="toolbar">
            <el-button v-if="isMobile" @click="scheduleFiltersOpen = !scheduleFiltersOpen">
              <Filter />
              {{ scheduleFiltersOpen ? '收起' : '筛选' }}
            </el-button>
            <template v-if="!isMobile || scheduleFiltersOpen">
              <div class="xf-field">
                <span class="xf-field__label">日期</span>
                <el-date-picker
                  type="daterange"
                  class="xf-w-240"
                  v-model="scheduleDateRange"
                  value-format="YYYY-MM-DD"
                  :clearable="true"
                />
              </div>
              <div class="xf-field">
                <span class="xf-field__label">坐席</span>
                <el-select
 class="xf-w-180"
 v-model="scheduleQuery.seatId"
 clearable
 filterable
 placeholder="全部"
                  
                >
<el-option v-for="(opt, optIdx) in seatSelectOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
              </div>
              <div class="xf-field">
                <span class="xf-field__label">班次</span>
                <el-select
 class="xf-w-180"
 v-model="scheduleQuery.shiftId"
 clearable
 filterable
 placeholder="全部"
                  
                >
<el-option v-for="(opt, optIdx) in shiftSelectOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
              </div>
            </template>
            <el-button type="primary" @click="searchSchedule">查询</el-button>
            <el-button v-if="!isMobile || scheduleFiltersOpen" @click="resetScheduleQuery">
              <Refresh />
              重置
            </el-button>
            <div class="toolbar__right">
              <el-button type="primary" @click="openCreate">
                <Plus />
                {{ isMobile ? '新建' : '新建排班' }}
              </el-button>
            </div>
          </div>

          <el-alert
 type="info"
 show-icon
 closable
 close-text="关闭"
 title="同一坐席同一天只能有一条排班，重复提交会被拒绝。班次停用后不能再用于新排班，已排的班次保留展示。"
 class="xf-mb-md"
          />

          <el-table v-if="!isMobile" :data="scheduleList" v-loading="scheduleLoading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="workDate" label="排班日期" width="110">
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="坐席" width="160">
        <template #default="{ row }">
        <div class="seat-cell">
        <span class="seat-cell__name">{{ seatLabel(row) }}</span>
        <span class="seat-cell__sub">{{ seatSub(row) }}</span>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="班次" width="120" show-overflow-tooltip>
        <template #default="{ row }">
        {{ row.shiftName || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="时段" width="150">
        <template #default="{ row }">
        {{ row.startTime || '—' }} - {{ row.endTime || '—' }}
        <el-tag v-if="isCrossDay(row.startTime, row.endTime)" class="xf-ml-xs">
        次日
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="100">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="workDate" label="排班日期" width="118">
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="坐席" width="190">
        <template #default="{ row }">
        <div class="seat-cell">
        <span class="seat-cell__name">{{ seatLabel(row) }}</span>
        <span class="seat-cell__sub">{{ seatSub(row) }}</span>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="班次" width="140" show-overflow-tooltip>
        <template #default="{ row }">
        {{ row.shiftName || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="时段" width="160">
        <template #default="{ row }">
        {{ row.startTime || '—' }} - {{ row.endTime || '—' }}
        <el-tag v-if="isCrossDay(row.startTime, row.endTime)" class="xf-ml-xs">
        次日
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="remark" label="备注" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-else label="操作" width="110">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openEdit(row)">编辑</a>
        <a class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="scheduleEmptyText">
        <template #action>
        <el-button v-if="scheduleError" type="link" @click="fetchScheduleList">
        重新加载
        </el-button>
        <el-button v-else-if="hasScheduleFilter" type="link" @click="resetScheduleQuery">
        清空筛选
        </el-button>
        <el-button v-else type="primary" @click="openCreate">新建排班</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
          <el-pagination
            :current-page="schedulePagination.current"
            :page-size="schedulePagination.pageSize"
            :total="schedulePagination.total"
            :page-sizes="[10, 20, 50, 100]"
 layout="total, sizes, prev, pager, next"
            @change="onScheduleTableChange"
          />

          <template v-if="isMobile">
            <MobileCardList
              :items="scheduleList"
              :loading="scheduleLoading"
              :empty-description="scheduleEmptyText"
            >
              <template #empty-action>
                <el-button v-if="scheduleError" type="link" @click="fetchScheduleList">
                  重新加载
                </el-button>
                <el-button v-else-if="hasScheduleFilter" type="link" @click="resetScheduleQuery">
                  清空筛选
                </el-button>
                <el-button v-else type="primary" @click="openCreate">新建排班</el-button>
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
                  <el-tag>{{ item.workDate }}</el-tag>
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
        </el-tab-pane>

        <el-tab-pane name="shift" label="班次管理">
          <div class="toolbar">
            <el-button v-if="isMobile" @click="shiftFiltersOpen = !shiftFiltersOpen">
              <Filter />
              {{ shiftFiltersOpen ? '收起' : '筛选' }}
            </el-button>
            <template v-if="!isMobile || shiftFiltersOpen">
              <div class="xf-field">
                <span class="xf-field__label">班次名称</span>
                <el-input
 class="xf-w-180"
 v-model="shiftQuery.name"
 clearable
 placeholder="全部"
                />
              </div>
              <div class="xf-field">
                <span class="xf-field__label">启用</span>
                <el-select
 class="xf-w-130"
 v-model="shiftQuery.enabled"
 clearable
 placeholder="全部"
                  
                >
<el-option v-for="(opt, optIdx) in [
                    { label: '启用', value: true },
                    { label: '停用', value: false }
                  ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
              </div>
            </template>
            <el-button type="primary" @click="searchShifts">查询</el-button>
            <el-button v-if="!isMobile || shiftFiltersOpen" @click="resetShiftQuery">
              <Refresh />
              重置
            </el-button>
            <div class="toolbar__right">
              <el-button type="primary" @click="openShiftCreate">
                <Plus />
                {{ isMobile ? '新建' : '新建班次' }}
              </el-button>
            </div>
          </div>

          <el-table v-if="!isMobile" :data="shiftList" v-loading="shiftLoading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="name" label="班次名称" width="140" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="时段" width="170">
        <template #default="{ row }">
        {{ shiftTimeText(row) }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="启用" width="70">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 size="small"
        :loading="switchLoading === row.id"
        @change="(checked: boolean) => toggleShift(row, checked)"
        />
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="110">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openShiftEdit(row)">编辑</a>
        <a class="danger-link" @click="confirmRemoveShift(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="name" label="班次名称" width="160" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="时段" width="190">
        <template #default="{ row }">
        {{ shiftTimeText(row) }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" prop="remark" label="备注" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isNarrowTable)" label="启用" width="80">
        <template #default="{ row }">
        <el-switch
        :model-value="row.enabled !== false"
 size="small"
        :loading="switchLoading === row.id"
        @change="(checked: boolean) => toggleShift(row, checked)"
        />
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="120">
        <template #default="{ row }">
        <div class="action-cell">
        <a @click="openShiftEdit(row)">编辑</a>
        <a class="danger-link" @click="confirmRemoveShift(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState :description="shiftEmptyText">
        <template #action>
        <el-button v-if="shiftError" type="link" @click="fetchShiftList">
        重新加载
        </el-button>
        <el-button v-else-if="hasShiftFilter" type="link" @click="resetShiftQuery">
        清空筛选
        </el-button>
        <el-button v-else type="primary" @click="openShiftCreate">新建班次</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
          <el-pagination
            :current-page="shiftPagination.current"
            :page-size="shiftPagination.pageSize"
            :total="shiftPagination.total"
            :page-sizes="[10, 20, 50, 100]"
 layout="total, sizes, prev, pager, next"
            @change="onShiftTableChange"
          />

          <template v-if="isMobile">
            <MobileCardList
              :items="shiftList"
              :loading="shiftLoading"
              :empty-description="shiftEmptyText"
            >
              <template #empty-action>
                <el-button v-if="shiftError" type="link" @click="fetchShiftList">
                  重新加载
                </el-button>
                <el-button v-else-if="hasShiftFilter" type="link" @click="resetShiftQuery">
                  清空筛选
                </el-button>
                <el-button v-else type="primary" @click="openShiftCreate">新建班次</el-button>
              </template>
              <template #item="{ item }">
                <div class="xf-mcard__head">
                  <div>
                    <div class="xf-mcard__title">{{ item.name }}</div>
                    <div class="xf-mcard__sub">{{ shiftTimeText(item) }}</div>
                  </div>
                  <el-switch
                    :model-value="item.enabled !== false"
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
        </el-tab-pane>
      </el-tabs>
    </div>

    <el-dialog
 v-model="formVisible"
      :title="editingId ? '编辑排班' : '新建排班'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-form-item
 label="坐席"
 required
          
          :error="fieldHelp('seatId')"
        >
          <el-select
 v-model="form.seatId"
 filterable
 placeholder="选择坐席"
            
          >
<el-option v-for="(opt, optIdx) in seatSelectOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        </el-form-item>
        <el-form-item
 label="班次"
 required
          
          :error="fieldHelp('shiftId')"
        >
          <el-select
 v-model="form.shiftId"
 filterable
 placeholder="选择班次（仅启用中的班次）"
            
          >
<el-option v-for="(opt, optIdx) in shiftSelectOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        </el-form-item>
        <el-form-item
 label="排班日期"
 required
          
          :error="fieldHelp('workDay')"
        >
          <el-date-picker class="xf-w-full" v-model="workDay" value-format="YYYY-MM-DD" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" placeholder="可空" />
        </el-form-item>
      </el-form>
    <template #footer>
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
        </template>
</el-dialog>

    <el-dialog
 v-model="shiftFormVisible"
      :title="shiftEditingId ? '编辑班次' : '新建班次'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-form-item
 label="班次名称"
 required
          
          :error="fieldHelp('name')"
        >
          <el-input v-model="shiftForm.name" placeholder="如 早班 / 晚班 / 夜班" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item
 label="开始时间"
 required
              
              :error="fieldHelp('startTime')"
            >
              <el-time-picker
                class="xf-w-full"
                v-model="startTimeValue"
                format="HH:mm"
                value-format="HH:mm:ss"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
 label="结束时间"
 required
              
              :error="fieldHelp('endTime')"
            >
              <el-time-picker
                class="xf-w-full"
                v-model="endTimeValue"
                format="HH:mm"
                value-format="HH:mm:ss"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="shiftForm.remark" placeholder="可空" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="shiftForm.enabled" />
        </el-form-item>
        <el-alert
 v-if="isCrossDay(startTimeValue ?? '', endTimeValue ?? '')"
 type="info"
 show-icon
 title="结束时间早于开始时间，将按跨天处理（如 22:00-06:00 表示到次日早上）。"
        />
      </el-form>
    <template #footer>
          <el-button @click="shiftFormVisible = false">取消</el-button>
          <el-button type="primary" :loading="shiftFormLoading" @click="submitShift">保存</el-button>
        </template>
</el-dialog>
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
