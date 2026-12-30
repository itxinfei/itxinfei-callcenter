<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { getUser } from '@/utils/auth'
import {
  deleteUsers,
  enableUser,
  flattenTree,
  getOrgTree,
  getRoleTree,
  pageUsers,
  resetUserPassword,
  type SystemUser,
} from '@/apis/systemUser'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import { useViewport } from '@/composables/useViewport'
import UserFilterBar from './components/UserFilterBar.vue'
import UserTablePane from './components/UserTablePane.vue'
import UserFormDialog from './components/UserFormDialog.vue'
import { deleteBlockedReason, type UserListQuery } from './components/user-shared'

const { isMobile } = useViewport()
/** 1200 以下内容区不到 960，十列塞不下；收掉「昵称/角色/手机/登录次数」，都留在编辑弹窗里 */
const { isMobile: isNarrowTable } = useViewport(1200)

const loading = ref(false)
/** 接口失败不当作"还没有系统用户" */
const loadError = ref(false)
const list = ref<SystemUser[]>([])
const total = ref(0)
const currentLoginId = getUser()?.loginId || ''

const query = reactive<UserListQuery>({
  loginId: '',
  nickName: '',
  userName: '',
  telephone: '',
  pageNum: 1,
  pageSize: 20,
})

const roleOptions = ref<Array<{ label: string; value: Id }>>([])
const orgOptions = ref<Array<{ label: string; value: Id }>>([])

async function loadOptions() {
  try {
    const [roles, orgs] = await Promise.all([getRoleTree(), getOrgTree()])
    roleOptions.value = flattenTree(roles.data ?? [])
    orgOptions.value = flattenTree(orgs.data ?? [])
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

async function fetchList() {
  loading.value = true
  loadError.value = false
  try {
    const res = await pageUsers({
      ...query,
      loginId: query.loginId.trim() || undefined,
      nickName: query.nickName.trim() || undefined,
      userName: query.userName.trim() || undefined,
      telephone: query.telephone.trim() || undefined
    })
    list.value = res.data?.list ?? []
    total.value = res.data?.total ?? 0
  } catch (e) {
    list.value = []
    total.value = 0
    loadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  fetchList()
}

function resetQuery() {
  query.loginId = ''
  query.nickName = ''
  query.userName = ''
  query.telephone = ''
  query.pageNum = 1
  query.pageSize = 20
  fetchList()
}

function onTableChange(current = 1, pageSize = 20) {
  query.pageNum = current ?? 1
  query.pageSize = pageSize ?? 20
  fetchList()
}

/* ── 新建 / 编辑：表单与提交都在 UserFormDialog，这里只负责开合与选中行 ── */
const formVisible = ref(false)
const editingRecord = ref<SystemUser | null>(null)

function openCreate() {
  editingRecord.value = null
  formVisible.value = true
}

function openEdit(record: SystemUser) {
  if (!record.id) return
  editingRecord.value = record
  formVisible.value = true
}

function confirmToggle(record: SystemUser) {
  if (!record.id) return
  const next = record.activationStatus === false
  confirmAction({
    title: next ? '启用用户' : '停用用户',
    content: `确认${next ? '启用' : '停用'}「${record.loginId}」？`,
    okText: next ? '启用' : '停用',
    okType: next ? 'primary' : 'danger',
    async onOk() {
      try {
        await enableUser(record.id as Id, next)
        message.success(`${next ? '已启用' : '已停用'}用户 ${record.loginId}`)
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    },
  })
}

function confirmReset(record: SystemUser) {
  if (!record.id) return
  confirmAction({
    title: '重置密码',
    content: `确认把「${record.loginId}」的密码重置为系统默认密码？`,
    okText: '重置',
    async onOk() {
      try {
        await resetUserPassword([record.id as Id])
        message.success(`已重置用户 ${record.loginId} 的密码`)
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    },
  })
}

function confirmRemove(record: SystemUser) {
  if (!record.id) return
  const blocked = deleteBlockedReason(record, currentLoginId)
  if (blocked) {
    message.warning(blocked)
    return
  }
  confirmAction({
    title: '删除用户',
    content: `确认删除「${record.loginId}」？账号会立即失效、列表不再显示，历史记录仍保留。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await deleteUsers(String(record.id))
        message.success(`已删除用户 ${record.loginId}`)
        if (list.value.length === 1 && query.pageNum > 1) query.pageNum -= 1
        fetchList()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    },
  })
}

onMounted(() => {
  loadOptions()
  fetchList()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <UserFilterBar
        :is-mobile="isMobile"
        :query="query"
        @search="search"
        @reset="resetQuery"
        @create="openCreate"
      />

      <UserTablePane
        :list="list"
        :loading="loading"
        :load-error="loadError"
        :query="query"
        :page-num="query.pageNum"
        :page-size="query.pageSize"
        :total="total"
        :is-narrow-table="isNarrowTable"
        :is-mobile="isMobile"
        :current-login-id="currentLoginId"
        @change="onTableChange"
        @reload="fetchList"
        @reset="resetQuery"
        @create="openCreate"
        @edit="openEdit"
        @reset-password="confirmReset"
        @toggle="confirmToggle"
        @remove="confirmRemove"
      />
    </div>

    <UserFormDialog
      v-model:open="formVisible"
      :record="editingRecord"
      :org-options="orgOptions"
      :role-options="roleOptions"
      @saved="fetchList"
    />
  </div>
</template>
