<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import dayjs from 'dayjs'
import { addOutboundCallback } from '@/apis/outbound'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{
  open: boolean
  taskId?: string
  /** 从号码行带出的客户号码 */
  phone?: string
}>()

const emit = defineEmits<{
  'update:open': [value: boolean]
  saved: []
}>()

const visible = computed({
  get: () => props.open,
  set: (value: boolean) => emit('update:open', value)
})

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

const callbackLoading = ref(false)
const callbackForm = reactive({
  phone: '',
  nextCallTime: '',
  paramsText: ''
})

watch(
  () => props.open,
  (value) => {
    if (!value) return
    callbackForm.phone = props.phone ?? ''
    // 默认约明天上午 10:00，坐席可改；提交前还会校验必须晚于当前时间
    callbackForm.nextCallTime = dayjs().add(1, 'day').hour(10).minute(0).format('YYYY-MM-DD HH:mm')
    callbackForm.paramsText = ''
    resetFieldErrors()
  }
)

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
  if (!props.taskId) return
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
    await addOutboundCallback(props.taskId, {
      phone: callbackForm.phone.trim(),
      nextCallTime: dayjs(callbackForm.nextCallTime).format('YYYY-MM-DD HH:mm'),
      params
    })
    message.success('已加入预约回拨，到点自动呼出')
    visible.value = false
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    callbackLoading.value = false
  }
}
</script>

<template>
  <!-- 预约回拨 -->
  <el-dialog
    v-model="visible"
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
        <el-input type="textarea" v-model="callbackForm.paramsText" :rows="3" placeholder='JSON 对象，如 {"play":"您好","userId":"123"}' />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="callbackLoading" @click="submitCallback">保存</el-button>
    </template>
  </el-dialog>
</template>
