<script setup lang="ts">
import { computed } from 'vue'

interface CreateFormModel {
  tenantName: string
  contactName: string
  contactPhone: string
  domain: string
  accountNumber: number
  expireTime: string | null
}

/** 新建租户弹层：createForm 为父页传入的响应式对象，创建动作仍走父页 submitCreate */
const props = defineProps<{
  open: boolean
  createLoading: boolean
  createForm: CreateFormModel
  submitCreate: () => void
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
}>()

const createVisible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value)
})
</script>

<template>
      <el-dialog
 width="640px"
 v-model="createVisible"
 title="新建租户"
        
        
        
      >
        <el-alert
 type="info"
 show-icon
 title="租户生命周期仍由底座负责"
 description="创建时底座会生成租户编码、默认部门、管理员角色、默认字典和 admin 用户；本页只做入口与审计，不复制一套租户模型。"
        />
        <el-form label-position="top" class="enter-form">
          <el-form-item label="租户名称" required>
            <el-input v-model="createForm.tenantName" :maxlength="50" placeholder="例如：华东客服中心" />
          </el-form-item>
          <el-form-item label="联系人">
            <el-input v-model="createForm.contactName" :maxlength="20" placeholder="选填" />
          </el-form-item>
          <el-form-item label="联系电话">
            <el-input v-model="createForm.contactPhone" :maxlength="11" placeholder="选填，11 位手机号" />
          </el-form-item>
          <el-form-item label="域名">
            <el-input v-model="createForm.domain" :maxlength="40" placeholder="选填，租户独立域名" />
          </el-form-item>
          <el-form-item label="账号额度">
            <el-input-number class="xf-w-full" v-model="createForm.accountNumber" :min="-1" />
            <div class="muted">-1 表示不限；后续可在租户列表继续调整。</div>
          </el-form-item>
          <el-form-item label="到期时间">
            <el-date-picker
              class="xf-w-full"
              v-model="createForm.expireTime"
              type="datetime"
              format="YYYY-MM-DD HH:mm:ss"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="留空表示长期有效"
            />
          </el-form-item>
        </el-form>
      <template #footer>
          <el-button @click="createVisible = false">取消</el-button>
          <el-button type="primary" :loading="createLoading" @click="submitCreate">创建</el-button>
        </template>
</el-dialog>
</template>

<style scoped lang="less">
@import './tenant-shared.less';
</style>
