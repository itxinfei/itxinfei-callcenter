<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { changeSeatStatus, SEAT_STATUS_OPTIONS, type Seat } from '@/apis/seat'
import { getErrorMessage } from '@/utils/error'

const props = defineProps<{
  open: boolean
  seat: Seat | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'saved'): void
}>()

const statusLoading = ref(false)
const statusValue = ref<number>(0)

watch(
  () => props.open,
  (open) => {
    if (!open) return
    statusValue.value = props.seat?.status ?? 0
  }
)

async function submitStatus() {
  if (!props.seat?.id) return
  statusLoading.value = true
  try {
    const res = await changeSeatStatus(props.seat.id, statusValue.value)
    if (res.data === false) {
      message.warning('状态切换未生效')
      return
    }
    message.success(
      `已将坐席 ${props.seat?.seatNo ?? ''} 切换为${
        SEAT_STATUS_OPTIONS.find((item) => item.value === statusValue.value)?.label ?? '新状态'
      }`
    )
    emit('update:open', false)
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    statusLoading.value = false
  }
}

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-dialog v-model="visible" width="480px" title="切换坐席状态">
    <p class="tip">坐席：{{ seat?.seatNo }} {{ seat?.name }}</p>
    <el-select class="xf-w-full" v-model="statusValue">
      <el-option
        v-for="(opt, optIdx) in SEAT_STATUS_OPTIONS"
        :key="optIdx"
        :label="opt.label"
        :value="opt.value"
      />
    </el-select>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="statusLoading" @click="submitStatus">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="less">
@import './seat-shared.less';
</style>
