<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { createShift, isCrossDay, updateShift, type CallShift } from '@/apis/seatSchedule'
import type { Id } from '@/apis/types'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{
  open: boolean
  record: CallShift | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'saved'): void
}>()

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const shiftEditingId = computed(() => props.record?.id ?? null)
const shiftFormLoading = ref(false)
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

watch(
  () => props.open,
  (open) => {
    if (!open) return
    resetFieldErrors()
    shiftForm.name = ''
    shiftForm.remark = ''
    shiftForm.enabled = true
    startTimeValue.value = undefined
    endTimeValue.value = undefined
    if (props.record) {
      shiftForm.name = props.record.name
      shiftForm.remark = props.record.remark ?? ''
      shiftForm.enabled = props.record.enabled !== false
      startTimeValue.value = parseLocalTime(props.record.startTime)
      endTimeValue.value = parseLocalTime(props.record.endTime)
    }
  }
)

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
    emit('update:open', false)
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    shiftFormLoading.value = false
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
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="shiftFormLoading" @click="submitShift">保存</el-button>
    </template>
  </el-dialog>
</template>
