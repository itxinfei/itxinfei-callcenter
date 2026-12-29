<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { bindSeatExtension, type Seat } from '@/apis/seat'
import type { Id } from '@/apis/types'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'

const props = defineProps<{
  open: boolean
  seat: Seat | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (
    e: 'bound',
    payload: { id: Id; extension: string; seatNo: string; name: string }
  ): void
}>()

const { fail: failField, reset: resetFieldErrors, help: fieldHelp } = useFieldErrors()

const extLoading = ref(false)
const extValue = ref('')

watch(
  () => props.open,
  (open) => {
    if (!open) return
    extValue.value = props.seat?.extension ?? ''
    resetFieldErrors()
  }
)

async function submitExtension() {
  const extension = extValue.value?.trim()
  if (!extension) return failField('extension', '分机号不能为空')
  const seat = props.seat
  const seatId = seat?.id
  if (!seat || !seatId) return
  resetFieldErrors()
  extLoading.value = true
  try {
    await bindSeatExtension(seatId, extension)
    message.success('已绑定分机并下发到 Asterisk')
    emit('update:open', false)
    emit('bound', {
      id: seatId,
      extension,
      seatNo: seat.seatNo,
      name: seat.name
    })
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    extLoading.value = false
  }
}

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-dialog v-model="visible" width="480px" title="绑定分机">
    <p class="tip">坐席：{{ seat?.seatNo }} {{ seat?.name }}</p>
    <p class="tip">保存后会写入 Asterisk 三张 realtime 表，并把注册密码返回给你。</p>
    <el-form label-position="top">
      <el-form-item label="分机号" :error="fieldHelp('extension')">
        <el-input v-model="extValue" placeholder="2-16 位数字，如 1001" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="extLoading" @click="submitExtension">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="less">
@import './seat-shared.less';
</style>
