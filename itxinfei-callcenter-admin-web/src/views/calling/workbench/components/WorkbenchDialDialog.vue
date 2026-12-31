<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { originateCall } from '@/apis/callControl'
import type { WorkbenchSeat } from '@/apis/seatWorkbench'
import { getErrorMessage } from '@/utils/error'

const visible = defineModel<boolean>({ required: true })
const props = defineProps<{ seat: WorkbenchSeat | null; isMobile: boolean }>()
const emit = defineEmits<{ submitted: [] }>()

const target = ref('')
const loading = ref(false)
const error = ref('')

/** 每次打开清空上一次填写与报错，与父页原 openDial 的复位一致 */
watch(
  () => visible.value,
  (open) => {
    if (!open) return
    target.value = ''
    error.value = ''
  }
)

const DIAL_PATTERN = /^[\d*#+-]{3,20}$/

async function submit() {
  if (!props.seat?.id) return
  const value = target.value.replace(/\s/g, '')
  if (!value) {
    error.value = '先填被叫号码'
    return
  }
  if (!DIAL_PATTERN.test(value)) {
    error.value = '号码只允许数字、*、#、+，长度 3–20 位'
    return
  }
  error.value = ''
  loading.value = true
  try {
    await originateCall({ seatId: props.seat.id, target: value })
    message.success(`已向 ${value} 发起呼叫，先接起坐席话机，客户那头才会响`)
    visible.value = false
    emit('submitted')
  } catch (e) {
    error.value = getErrorMessage(e)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <el-dialog
 v-model="visible"
    :title="`外呼 · ${seat?.seatNo ?? ''} ${seat?.name ?? ''}`"
    :width="isMobile ? '100%' : '480px'"



  >
    <el-form label-position="top">
      <el-form-item label="用哪个分机拨" required>
        <el-input :value="seat?.extension ?? ''" disabled />
        <div class="form-hint">坐席话机先振铃，接起后系统再拨通被叫，两边接通才算一通</div>
      </el-form-item>
      <el-form-item label="被叫号码" required>
        <el-input
          v-model="target"
          placeholder="手机号 / 座机号 / 内部分机"
          clearable
          @keyup.enter="submit"
          @change="error = ''"
        />
        <div v-if="error" class="form-error">{{ error }}</div>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="loading" @click="submit">呼叫</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="less">
@import './workbench-dialog.less';
</style>
