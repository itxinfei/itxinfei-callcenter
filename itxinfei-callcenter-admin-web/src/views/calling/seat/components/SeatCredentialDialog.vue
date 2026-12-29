<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  getSeatExtension,
  resetSeatExtensionPassword,
  type ExtensionCredential,
  type Seat
} from '@/apis/seat'
import { confirmAction } from '@/utils/confirm'
import { getErrorMessage } from '@/utils/error'

const props = defineProps<{
  open: boolean
  seat: Seat | null
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
}>()

const credentialLoading = ref(false)
const credential = ref<ExtensionCredential | null>(null)

watch(
  () => props.open,
  async (open) => {
    if (!open || !props.seat?.id) return
    credentialLoading.value = true
    try {
      const res = await getSeatExtension(props.seat.id)
      credential.value = res.data ?? null
    } catch (e) {
      credential.value = null
      message.error(getErrorMessage(e))
    } finally {
      credentialLoading.value = false
    }
  }
)

function resetPassword() {
  const seat = props.seat
  const seatId = seat?.id
  if (!seat || seatId === undefined) return
  confirmAction({
    title: '重置分机密码',
    content: `重置后「${seat.seatNo} ${seat.name}」的旧 SIP 密码立即失效，已注册的话机会掉线，需要用新密码重新注册。`,
    okText: '重置',
    onOk: async () => {
      credentialLoading.value = true
      try {
        const res = await resetSeatExtensionPassword(seatId)
        credential.value = res.data ?? null
        message.success('密码已重置，旧密码立即失效')
      } catch (e) {
        message.error(getErrorMessage(e))
      } finally {
        credentialLoading.value = false
      }
    }
  })
}

async function copyCredential() {
  if (!credential.value) return
  const text = `分机：${credential.value.extension}\nSIP 用户名：${credential.value.username}\n密码：${credential.value.password}\n传输：${credential.value.transport ?? ''}\n上下文：${credential.value.context ?? ''}`
  try {
    await navigator.clipboard.writeText(text)
    message.success('已复制注册信息')
  } catch {
    message.warning('浏览器未授权剪贴板，请手动选中复制')
  }
}

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
  <el-dialog v-model="visible" title="分机注册信息" width="480px">
    <div class="xf-spin-box" v-loading="credentialLoading">
      <p class="tip">坐席：{{ seat?.seatNo }} {{ seat?.name }}</p>
      <el-descriptions v-if="credential" border :column="1" size="small">
        <el-descriptions-item label="逻辑分机号">{{ credential.extension }}</el-descriptions-item>
        <el-descriptions-item label="SIP 用户名">{{ credential.username }}</el-descriptions-item>
        <el-descriptions-item label="密码">
          <span class="credential">{{ credential.password }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="传输">{{ credential.transport || '—' }}</el-descriptions-item>
        <el-descriptions-item label="上下文">{{ credential.context || '—' }}</el-descriptions-item>
      </el-descriptions>
      <p class="tip">密码只在绑定和重置时返回，请让坐席写入话机或软电话后妥善保存。</p>
      <div class="credential__actions">
        <el-button type="primary" @click="copyCredential">复制注册信息</el-button>
        <el-button danger :loading="credentialLoading" @click="resetPassword">重置密码</el-button>
        <el-button @click="visible = false">关闭</el-button>
      </div>
    </div>
  </el-dialog>
</template>

<style scoped lang="less">
@import './seat-shared.less';

.credential {
  font-family: 'SFMono-Regular', Consolas, monospace;
  font-size: var(--xf-font);
  font-weight: 600;
  letter-spacing: 0.5px;
}

.credential__actions {
  display: flex;
  gap: var(--xf-gap);
  margin-top: var(--xf-gap-md);
}
</style>
