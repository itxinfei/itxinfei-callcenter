<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  consultCall,
  conferenceCall,
  transferCall as transferCallApi,
  type CallControlCall
} from '@/apis/callControl'
import type { WorkbenchSeat } from '@/apis/seatWorkbench'
import { getErrorMessage } from '@/utils/error'
import type { TransferMode } from './types'

const visible = defineModel<boolean>({ required: true })
const props = defineProps<{
  mode: TransferMode
  seat: WorkbenchSeat | null
  call: CallControlCall | null
  /** 可选分机来源，与父页坐席列表同口径 */
  seats: WorkbenchSeat[]
  isMobile: boolean
}>()
const emit = defineEmits<{ submitted: [] }>()

const target = ref('')
const saving = ref(false)
const error = ref('')

/** 每次打开清空上一次填写与报错，与父页原 openTransfer 的复位一致 */
watch(
  () => visible.value,
  (open) => {
    if (!open) return
    target.value = ''
    error.value = ''
  }
)

const title = computed(() =>
  props.mode === 'consult' ? '咨询转' : props.mode === 'conference' ? '三方会议' : '转接通话'
)

const hint = computed(() => {
  if (props.mode === 'consult') {
    return `客户先听等待音乐，${props.seat?.name || '坐席'} 与被咨询方通话；确认后点“完成咨询”把客户转过去。`
  }
  if (props.mode === 'conference') {
    return `客户、${props.seat?.name || '坐席'} 与第三方同时进入会议；会议结束前三方都能听见。`
  }
  return `转接后 ${props.seat?.name || '当前坐席'} 会退出这通电话，客户直接与目标通话。`
})

/** 可转接的分机：排除当前坐席自己，避免把客户转回同一分机 */
const options = computed(() =>
  props.seats
    .filter((seat) => seat.extension && seat.id !== props.seat?.id)
    .map((seat) => ({ value: seat.extension as string, label: `${seat.extension} · ${seat.name}` }))
)

async function submit() {
  const value = target.value.trim()
  if (!/^[0-9*#+]{2,32}$/.test(value)) {
    error.value = '只能填分机号或外部号码，2–32 位数字，可带 * # +'
    return
  }
  if (value === props.seat?.extension) {
    error.value = '不能转给当前坐席自己的分机'
    return
  }
  if (!props.call) {
    error.value = '没有可操作的在途通话'
    return
  }
  saving.value = true
  try {
    if (props.mode === 'consult') {
      await consultCall(props.call.callId, value)
      message.success(`已呼叫 ${value}，接通后可完成或取消咨询`)
    } else if (props.mode === 'conference') {
      await conferenceCall(props.call.callId, value)
      message.success(`正在邀请 ${value} 进入会议`)
    } else {
      await transferCallApi(props.call.callId, value)
      message.success(`已转接至 ${value}`)
    }
    visible.value = false
    emit('submitted')
  } catch (e) {
    error.value = getErrorMessage(e)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <el-dialog
 v-model="visible"
    :title="title"
    :width="isMobile ? '100%' : '480px'"



  >
    <el-form label-position="top">
      <el-form-item :label="mode === 'consult' ? '咨询谁' : mode === 'conference' ? '邀请谁入会' : '转接给'">
        <el-select
v-model="target"
          filterable
          allow-create
          clearable
          placeholder="分机号或外部号码"
          @change="error = ''"
        >
          <el-option v-for="(opt, optIdx) in options" :key="optIdx" :label="opt.label" :value="opt.value" />
        </el-select>
        <div class="form-hint">可选本租户已绑分机的坐席，也可以直接填外部号码</div>
        <div v-if="error" class="form-error">{{ error }}</div>
      </el-form-item>
    </el-form>
    <div class="form-hint">{{ hint }}</div>
  <template #footer>
          <el-button @click="visible = false">取消</el-button>
          <el-button type="primary" :loading="saving" @click="submit">{{ mode === 'blind' ? '转接' : mode === 'consult' ? '发起咨询' : '邀请入会' }}</el-button>
        </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './workbench-dialog.less';
</style>
