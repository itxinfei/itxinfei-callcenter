<script setup lang="ts">
import { computed } from 'vue'
import type { PlatformTenant } from '@/apis/platform'

interface QuotaFormModel {
  accountNumber: number
  expireTime: string | null
  reason: string
}

/** 调整租户配额弹层：quotaForm 为父页传入的响应式对象，字段编辑后仍由父页 submitQuota 提交 */
const props = defineProps<{
  open: boolean
  quotaTarget: PlatformTenant | null
  quotaLoading: boolean
  quotaForm: QuotaFormModel
  submitQuota: () => void
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
}>()

const quotaVisible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
      <el-dialog
 width="640px"
 v-model="quotaVisible"
 title="调整租户配额"
        
             
   
        
      >
        <el-form label-position="top">
          <el-form-item label="目标租户">
            <el-input :value="quotaTarget ? `${quotaTarget.tenantName}（${quotaTarget.tenantCode}）` : ''" disabled />
          </el-form-item>
          <el-form-item label="账号额度">
            <el-input-number class="xf-w-full" v-model="quotaForm.accountNumber" :min="-1" />
            <div class="muted">-1 表示不限；只影响租户账号额度展示，不直接删除已有坐席。</div>
          </el-form-item>
          <el-form-item label="到期时间">
            <el-date-picker
              class="xf-w-full"
              v-model="quotaForm.expireTime"
              type="datetime"
              format="YYYY-MM-DD HH:mm:ss"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="留空表示不修改"
            />
          </el-form-item>
          <el-form-item label="调整原因" required>
            <el-input type="textarea" v-model="quotaForm.reason" :rows="3" placeholder="例如：续费 / 临时扩容" />
          </el-form-item>
        </el-form>
      <template #footer>
          <el-button @click="quotaVisible = false">取消</el-button>
          <el-button type="primary" :loading="quotaLoading" @click="submitQuota">保存</el-button>
        </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './tenant-shared.less';
</style>
