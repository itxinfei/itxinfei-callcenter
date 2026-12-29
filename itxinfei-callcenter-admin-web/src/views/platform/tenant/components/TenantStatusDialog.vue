<script setup lang="ts">
import { computed } from 'vue'
import type { PlatformTenant } from '@/apis/platform'

/** 停用 / 启用租户弹层：开关由父页持有，提交动作仍走父页 submitStatus */
const props = defineProps<{
  open: boolean
  statusTarget: PlatformTenant | null
  statusLoading: boolean
  statusReason: string
  isEnabled: (record: PlatformTenant) => boolean
  submitStatus: () => void
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'update:statusReason', value: string): void
}>()

const statusVisible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})

const statusReason = computed({
  get: () => props.statusReason,
  set: (value) => emit('update:statusReason', value)
})
</script>

<template>
      <el-dialog
 width="480px"
 v-model="statusVisible"
        :title="statusTarget && isEnabled(statusTarget) ? '停用租户' : '启用租户'"
        
        
        
      >
        <el-form label-position="top">
          <el-form-item label="目标租户">
            <el-input :value="statusTarget ? `${statusTarget.tenantName}（${statusTarget.tenantCode}）` : ''" disabled />
          </el-form-item>
          <el-form-item label="操作原因" required>
            <el-input type="textarea" v-model="statusReason" :rows="3" placeholder="例如：客户欠费 / 合同结束 / 恢复服务" />
          </el-form-item>
        </el-form>
        <p class="tip">停用后该租户的业务接口立即返回 403，已签发的普通令牌也会被挡住；平台审计会记录操作人、原因和时间。</p>
      <template #footer>
          <el-button @click="statusVisible = false">取消</el-button>
          <el-button type="primary" :loading="statusLoading" @click="submitStatus">{{ statusTarget && isEnabled(statusTarget) ? '停用' : '启用' }}</el-button>
        </template>
</el-dialog>
</template>

<style scoped lang="less">
.tip {
  margin: 0;
  font-size: var(--xf-font-xs);
  line-height: 1.7;
  color: var(--xf-text-3);
}
</style>
