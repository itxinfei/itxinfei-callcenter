<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  createSeatSchedule,
  updateSeatSchedule,
  type SeatScheduleRow
} from '@/apis/seatSchedule'
import type { Id } from '@/apis/types'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{
  open: boolean
  record: SeatScheduleRow | null
  seatSelectOptions: { value: Id | undefined; label: string }[]
  shiftSelectOptions: { value: Id | undefined; label: string }[]
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'saved'): void
}>()

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const editingId = computed(() => props.record?.id ?? null)
const formLoading = ref(false)
const form = reactive({
  seatId: undefined as Id | undefined,
  shiftId: undefined as Id | undefined,
  remark: ''
})
const workDay = ref<string | undefined>(undefined)

watch(
  () => props.open,
  (open) => {
    if (!open) return
    resetFieldErrors()
    form.seatId = undefined
    form.shiftId = undefined
    form.remark = ''
    workDay.value = undefined
    if (props.record) {
      form.seatId = props.record.seatId
      form.shiftId = props.record.shiftId
      form.remark = props.record.remark ?? ''
      workDay.value = props.record.workDate ? props.record.workDate.trim().slice(0, 10) : undefined
    }
  }
)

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
    emit('update:open', false)
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-dialog
    v-model="visible"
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
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>
