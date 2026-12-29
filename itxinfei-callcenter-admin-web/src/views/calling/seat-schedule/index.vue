<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  changeShiftEnabled,
  isCrossDay,
  listEnabledShifts,
  removeShift,
  type CallShift,
  type SeatScheduleRow
} from '@/apis/seatSchedule'
import { pageSeats, type Seat } from '@/apis/seat'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import { useViewport } from '@/composables/useViewport'
import SchedulePane from './components/SchedulePane.vue'
import ShiftPane from './components/ShiftPane.vue'
import SeatScheduleFormDialog from './components/SeatScheduleFormDialog.vue'
import ShiftFormDialog from './components/ShiftFormDialog.vue'

const { isMobile } = useViewport()
/** 1200 以下内容区收窄：表格收掉「备注」，只保留定位一条排班需要的字段 */
const { isMobile: isNarrowTable } = useViewport(1200)

const activeTab = ref<'schedule' | 'shift'>('schedule')
const schedulePaneRef = ref<InstanceType<typeof SchedulePane> | null>(null)
const shiftPaneRef = ref<InstanceType<typeof ShiftPane> | null>(null)
/** 班次列表切到该 Tab 才拉，首屏不浪费一次请求 */
function onTabChange(key: string) {
  if (key === 'shift') shiftPaneRef.value?.fetchShiftList()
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

// ---------------- 排班表单弹层 ----------------

const scheduleFormOpen = ref(false)
const scheduleFormRecord = ref<SeatScheduleRow | null>(null)

function openCreate() {
  scheduleFormRecord.value = null
  scheduleFormOpen.value = true
}

function openEdit(record: SeatScheduleRow) {
  scheduleFormRecord.value = record
  scheduleFormOpen.value = true
}

function onScheduleSaved() {
  schedulePaneRef.value?.fetchScheduleList()
}

// ---------------- 班次启用 / 删除（跨组件，依赖选项） ----------------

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
      await shiftPaneRef.value?.fetchShiftList()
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
        shiftPaneRef.value?.fetchShiftList()
        loadOptions()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

// ---------------- 班次表单弹层 ----------------

const shiftFormOpen = ref(false)
const shiftFormRecord = ref<CallShift | null>(null)

function openShiftCreate() {
  shiftFormRecord.value = null
  shiftFormOpen.value = true
}

function openShiftEdit(record: CallShift) {
  shiftFormRecord.value = record
  shiftFormOpen.value = true
}

function onShiftSaved() {
  shiftPaneRef.value?.fetchShiftList()
  loadOptions()
}

onMounted(() => {
  loadOptions()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <el-tabs v-model="activeTab" @change="onTabChange">
        <el-tab-pane name="schedule" label="排班表">
          <SchedulePane
            ref="schedulePaneRef"
            :seat-select-options="seatSelectOptions"
            :shift-select-options="shiftSelectOptions"
            :is-mobile="isMobile"
            :is-narrow-table="isNarrowTable"
            :open-create="openCreate"
            :open-edit="openEdit"
          />
        </el-tab-pane>

        <el-tab-pane name="shift" label="班次管理">
          <ShiftPane
            ref="shiftPaneRef"
            :is-mobile="isMobile"
            :is-narrow-table="isNarrowTable"
            :switch-loading="switchLoading"
            :toggle-shift="toggleShift"
            :confirm-remove-shift="confirmRemoveShift"
            :open-shift-create="openShiftCreate"
            :open-shift-edit="openShiftEdit"
          />
        </el-tab-pane>
      </el-tabs>
    </div>

    <SeatScheduleFormDialog
      :open="scheduleFormOpen"
      :record="scheduleFormRecord"
      :seat-select-options="seatSelectOptions"
      :shift-select-options="shiftSelectOptions"
      @update:open="scheduleFormOpen = $event"
      @saved="onScheduleSaved"
    />

    <ShiftFormDialog
      :open="shiftFormOpen"
      :record="shiftFormRecord"
      @update:open="shiftFormOpen = $event"
      @saved="onShiftSaved"
    />
  </div>
</template>
