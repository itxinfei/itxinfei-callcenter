<script setup lang="ts">
import { computed } from 'vue'
import type { PlatformTenant } from '@/apis/platform'

/** 进入租户弹层：作用域令牌由父页签发，原因与时长经 update 事件回写父页 */
const props = defineProps<{
  open: boolean
  enterTarget: PlatformTenant | null
  enterLoading: boolean
  enterReason: string
  enterMinutes: number
  submitEnter: () => void
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'update:enterReason', value: string): void
  (e: 'update:enterMinutes', value: number): void
}>()

const enterVisible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})

const enterReason = computed({
  get: () => props.enterReason,
  set: (value) => emit('update:enterReason', value)
})

const enterMinutes = computed({
  get: () => props.enterMinutes,
  set: (value) => emit('update:enterMinutes', value)
})
</script>

<template>
      <el-dialog
 width="640px"
 v-model="enterVisible"
 title="进入租户"
        
        
        
      >
        <el-alert
 type="warning"
 show-icon
 title="进入租户会切换当前登录令牌"
 description="新令牌只允许访问目标租户，不能操作平台后台；有效期内可随时从顶栏退出并恢复平台身份。"
        />
        <el-form label-position="top" class="enter-form">
          <el-form-item label="目标租户">
            <el-input :value="enterTarget ? `${enterTarget.tenantName}（${enterTarget.tenantCode}）` : ''" disabled />
          </el-form-item>
          <el-form-item label="进入原因" required>
            <el-input type="textarea" v-model="enterReason" :rows="3" placeholder="例如：客户工单 20261123-001，排查呼入未进队列" />
          </el-form-item>
          <el-form-item label="有效期（分钟）">
            <el-input-number class="xf-w-full" v-model="enterMinutes" :min="5" :max="120" />
            <div class="muted">5–120 分钟，默认 30 分钟；到期后令牌自动失效。</div>
          </el-form-item>
        </el-form>
      <template #footer>
          <el-button @click="enterVisible = false">取消</el-button>
          <el-button type="primary" :loading="enterLoading" @click="submitEnter">签发作用域令牌</el-button>
        </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './tenant-shared.less';
</style>
