<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  createUser,
  getUserRoleIds,
  pageUsers,
  setUserRoles,
  updateUser,
  type SystemUser,
} from '@/apis/systemUser'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'

const props = defineProps<{
  open: boolean
  /** null = 新建；带 id = 编辑（角色 IDs 打开时按需拉取，与原页一致） */
  record: SystemUser | null
  orgOptions: Array<{ label: string; value: Id }>
  roleOptions: Array<{ label: string; value: Id }>
}>()

const emit = defineEmits<{
  (e: 'update:open', value: boolean): void
  (e: 'saved'): void
}>()

const formLoading = ref(false)
const editingId = computed(() => props.record?.id ?? null)
const form = reactive({
  loginId: '',
  nickName: '',
  userName: '',
  telephone: '',
  email: '',
  orgId: undefined as Id | undefined,
  roleIds: [] as Id[],
  activationStatus: true,
})

function resetForm() {
  form.loginId = ''
  form.nickName = ''
  form.userName = ''
  form.telephone = ''
  form.email = ''
  form.orgId = undefined
  form.roleIds = []
  form.activationStatus = true
}

watch(
  () => props.open,
  async (open) => {
    if (!open) return
    resetForm()
    const record = props.record
    if (!record || !record.id) return
    form.loginId = record.loginId
    form.nickName = record.nickName ?? ''
    form.userName = record.userName ?? ''
    form.telephone = record.telephone ?? ''
    form.email = record.email ?? ''
    form.orgId = record.orgId
    form.activationStatus = record.activationStatus !== false
    try {
      const res = await getUserRoleIds(record.id)
      form.roleIds = (res.data ?? []).map((id) => id)
    } catch (e) {
      message.error(getErrorMessage(e))
    }
  },
)

function validate() {
  if (!form.loginId.trim()) return '登录名不能为空'
  if (form.telephone && !/^1\d{10}$/.test(form.telephone.trim())) return '手机号格式不正确'
  if (form.email && !/^\S+@\S+\.\S+$/.test(form.email.trim())) return '邮箱格式不正确'
  return ''
}

async function syncRoles(userId: Id) {
  const res = await setUserRoles([userId], form.roleIds)
  if (res.data === false) {
    message.warning('角色保存失败，请在列表中重新设置')
  }
}

async function submit() {
  const error = validate()
  if (error) {
    message.warning(error)
    return
  }
  formLoading.value = true
  try {
    const payload: SystemUser = {
      loginId: form.loginId.trim(),
      nickName: form.nickName.trim() || undefined,
      userName: form.userName.trim() || undefined,
      telephone: form.telephone.trim() || undefined,
      email: form.email.trim() || undefined,
      orgId: form.orgId,
      activationStatus: form.activationStatus,
      userType: 0,
    }
    if (editingId.value) {
      payload.id = editingId.value
      await updateUser(payload)
      await syncRoles(editingId.value)
      message.success('用户已更新')
    } else {
      await createUser(payload)
      const found = await pageUsers({ loginId: payload.loginId, pageNum: 1, pageSize: 5 })
      const created = found.data?.list?.find((item) => item.loginId === payload.loginId)
      if (created?.id) {
        await syncRoles(created.id)
      } else {
        message.warning('用户已创建，但未找到新用户ID，角色需在列表中重新设置')
      }
      message.success('用户已创建，默认密码见系统参数')
    }
    visible.value = false
    emit('saved')
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

const visible = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value),
})
</script>

<template>
  <el-dialog
    v-model="visible"
    :title="editingId ? '编辑用户' : '新建用户'"
    width="640px"
  >
    <el-form label-position="top">
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="登录名" required>
            <el-input v-model="form.loginId" placeholder="登录账号" :maxlength="50" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="昵称">
            <el-input v-model="form.nickName" placeholder="显示名称" :maxlength="50" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="姓名">
            <el-input v-model="form.userName" :maxlength="50" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="手机号">
            <el-input v-model="form.telephone" placeholder="11 位手机号" :maxlength="11" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="邮箱">
            <el-input v-model="form.email" :maxlength="80" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="部门">
            <el-select
              v-model="form.orgId"
              clearable
              filterable
              placeholder="选择部门"
            >
              <el-option
                v-for="(opt, optIdx) in orgOptions"
                :key="optIdx"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="角色">
            <el-select
              v-model="form.roleIds"
              multiple
              clearable
              filterable
              placeholder="选择角色，决定菜单与按钮权限"
            >
              <el-option
                v-for="(opt, optIdx) in roleOptions"
                :key="optIdx"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="账号状态">
            <el-switch v-model="form.activationStatus" active-text="启用" inactive-text="停用" inline-prompt />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>
