<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { forceResetSeat, type Seat } from '@/apis/seat'
import { getErrorMessage } from '@/utils/error'

const props = defineProps<{
  open: boolean
  seat: Seat | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'saved'): void
}>()

/** 仅对话机状态为「通话中」的行出现，避免误用 */
const FORCE_RESET_OPTIONS = [
  { label: '话后处理', value: 4 },
  { label: '空闲', value: 1 },
  { label: '离线', value: 0 }
]
const forceLoading = ref(false)
const forceValue = ref<number>(4)

watch(
  () => props.open,
  (open) => {
    if (!open) return
    forceValue.value = 4
  }
)

async function submitForceReset() {
  const seat = props.seat
  if (!seat?.id) return
  forceLoading.value = true
  try {
    const res = await forceResetSeat(seat.id, forceValue.value)
    if (res.data === false) {
      message.warning('强制复位未生效')
      return
    }
    // 后端按 Asterisk 通道快照对账，真有通话会返回业务错误，这里统一走 error 提示
    message.success(
      `已将坐席 ${seat.seatNo} 强制复位为${
        FORCE_RESET_OPTIONS.find((item) => item.value === forceValue.value)?.label ?? '新状态'
      }`
    )
    emit('update:open', false)
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    forceLoading.value = false
  }
}

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-dialog v-model="visible" width="480px" title="强制复位坐席">
    <p class="tip">仅用于坐席卡在「通话中」、实际已无通话的场景。后端会按 Asterisk 通道快照对账，仍有真实通话时会被拒绝。</p>
    <p class="tip">坐席：{{ seat?.seatNo }} {{ seat?.name }}</p>
    <el-form label-position="top">
      <el-form-item label="复位到">
        <el-select class="xf-w-full" v-model="forceValue">
          <el-option
            v-for="(opt, optIdx) in FORCE_RESET_OPTIONS"
            :key="optIdx"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="forceLoading" @click="submitForceReset">确认复位</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="less">
@import './seat-shared.less';
</style>
