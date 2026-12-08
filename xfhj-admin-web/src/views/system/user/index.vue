<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { getUser } from '@/utils/auth'
import { FilterOutlined, PlusOutlined, QuestionCircleOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons-vue'
import dayjs from 'dayjs'
import {
  createUser,
  deleteUsers,
  enableUser,
  flattenTree,
  getOrgTree,
  getRoleTree,
  getUserRoleIds,
  pageUsers,
  resetUserPassword,
  setUserRoles,
  updateUser,
  type SystemUser,
  type TreeOption
} from '@/apis/systemUser'
import { getErrorMessage } from '@/utils/error'
import { enabledTagColor } from '@/consts/status'
import type { Id } from '@/apis/types'
import EmptyState from '@/components/EmptyState.vue'
import MobileCardList from '@/components/MobileCardList.vue'
import MobilePager from '@/components/MobilePager.vue'
import { useViewport } from '@/composables/useViewport'

const { isMobile } = useViewport()
/* 手机端筛选默认收起，首屏优先露出列表 */
const filtersOpen = ref(false)
const loading = ref(false)
/** 接口失败不当作"还没有系统用户" */
const loadError = ref(false)
const list = ref<SystemUser[]>([])
const total = ref(0)
const currentLoginId = getUser()?.loginId || ''
/** 内置超管角色的主键（后端 RoleConstant.ROOT_ID），系统放行权限靠它识别 */
const SUPER_ADMIN_ROLE_ID = '1'

/**
 * 内置超级管理员或当前登录账号不允许删除，避免把自己或系统管理员删掉。
 * <br/>
 * 只看角色不看登录名：登录名允许改，身份不会跟着变。
 */
function deleteBlockedReason(record: SystemUser) {
  if (record.loginId === currentLoginId) return '不能删除当前登录账号'
  const roleIds = String(record.roleIds ?? '')
    .split(/[|,\s，、]+/)
    .map((item) => item.trim())
    .filter(Boolean)
  if (roleIds.includes(SUPER_ADMIN_ROLE_ID)) return '超级管理员账号不可删除'
  return ''
}

const query = reactive({
  loginId: '',
  nickName: '',
  userName: '',
  telephone: '',
  pageNum: 1,
  pageSize: 20
})

const roleOptions = ref<Array<{ label: string; value: Id }>>([])
const orgOptions = ref<Array<{ label: string; value: Id }>>([])

/** 1200 以下内容区不到 960，十列塞不下；收掉「昵称/角色/手机/登录次数」，都留在编辑弹窗里 */
const { isMobile: isNarrowTable } = useViewport(1200)

const columns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '登录名', dataIndex: 'loginId', width: 120, ellipsis: true },
        { title: '姓名', dataIndex: 'userName', width: 104 },
        { title: '部门', dataIndex: 'orgName', width: 100, ellipsis: true },
        { title: '状态', key: 'activationStatus', width: 80 },
        { title: '最后登录', key: 'lastLoginTime', width: 120 },
        { title: '操作', key: 'action', width: 150 }
      ]
    : [
        { title: '登录名', dataIndex: 'loginId', ellipsis: true },
        { title: '昵称', dataIndex: 'nickName', ellipsis: true },
        { title: '姓名', dataIndex: 'userName' },
        { title: '部门', dataIndex: 'orgName', ellipsis: true },
        { title: '角色', dataIndex: 'roleName', ellipsis: true },
        { title: '手机', dataIndex: 'telephone' },
        { title: '状态', key: 'activationStatus' },
        { title: '登录次数', key: 'loginCount', width: 100, align: 'right' },
        { title: '最后登录', key: 'lastLoginTime', width: 130 },
        { title: '操作', key: 'action', width: 160 }
      ]
)

const pagination = computed(() => ({
  current: query.pageNum,
  pageSize: query.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (value: number) => `共 ${value} 条`
}))

function formatTime(value?: string) {
  if (!value) return '—'
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm:ss') : value
}

async function loadOptions() {
  try {
    const [roles, orgs] = await Promise.all([getRoleTree(), getOrgTree()])
    roleOptions.value = flattenTree(roles.data ?? [])
    orgOptions.value = flattenTree(orgs.data ?? [])
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

const hasFilter = computed(
  () =>
    Boolean(query.loginId.trim()) ||
    Boolean(query.nickName.trim()) ||
    Boolean(query.userName.trim()) ||
    Boolean(query.telephone.trim())
)

const emptyText = computed(() =>
  loadError.value
    ? '用户列表暂时取不到，稍后重试'
    : hasFilter.value
      ? '这些条件下没有用户，换个条件再试'
      : '还没有系统用户，坐席之外的后台账号都在这里'
)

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
  fetchList()
}

function onTableChange(page: { current?: number; pageSize?: number }) {
  query.pageNum = page.current ?? 1
  query.pageSize = page.pageSize ?? 20
  fetchList()
}

function handleMobilePage(page: number) {
  query.pageNum = page
  fetchList()
}

const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | null>(null)
const form = reactive({
  loginId: '',
  nickName: '',
  userName: '',
  telephone: '',
  email: '',
  orgId: undefined as Id | undefined,
  roleIds: [] as Id[],
  activationStatus: true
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

function openCreate() {
  editingId.value = null
  resetForm()
  formVisible.value = true
}

async function openEdit(record: SystemUser) {
  if (!record.id) return
  editingId.value = record.id
  resetForm()
  formVisible.value = true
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
}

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
      userType: 0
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
    formVisible.value = false
    fetchList()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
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
    }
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
    }
  })
}

function confirmRemove(record: SystemUser) {
  if (!record.id) return
  const blocked = deleteBlockedReason(record)
  if (blocked) {
    message.warning(blocked)
    return
  }
  confirmAction({
    title: '删除用户',
    content: `确认删除「${record.loginId}」？删除后不可恢复。`,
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
    }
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
      <div class="toolbar">
        <span v-if="!isMobile" class="xf-help">
          <a-tooltip title="系统用户来自底座 tb_core_user；新建用户使用系统参数里的默认密码，停用后无法登录。角色决定菜单与按钮权限。">
            <a-button type="text" shape="circle" aria-label="用户管理说明">
              <QuestionCircleOutlined />
            </a-button>
          </a-tooltip>
        </span>
        <a-button v-if="isMobile" @click="filtersOpen = !filtersOpen">
          <FilterOutlined />
          {{ filtersOpen ? '收起' : '筛选' }}
        </a-button>
        <template v-if="!isMobile || filtersOpen">
          <div class="xf-field">
            <span class="xf-field__label">登录名</span>
            <a-input class="xf-w-130" v-model:value="query.loginId" allow-clear placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">昵称</span>
            <a-input class="xf-w-120" v-model:value="query.nickName" allow-clear placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">姓名</span>
            <a-input class="xf-w-110" v-model:value="query.userName" allow-clear placeholder="全部" />
          </div>
          <div class="xf-field">
            <span class="xf-field__label">手机</span>
            <a-input class="xf-w-130" v-model:value="query.telephone" allow-clear placeholder="全部" />
          </div>
        </template>
        <a-button type="primary" @click="search">
          <SearchOutlined />
          查询
        </a-button>
        <a-button v-if="!isMobile || filtersOpen" @click="resetQuery">
          <ReloadOutlined />
          重置
        </a-button>
        <div class="toolbar__right">
          <a-button v-permission="'SYSTEM_USER_ADD'" type="primary" @click="openCreate">
            <PlusOutlined />
            新建用户
          </a-button>
        </div>
      </div>

      <a-table
        v-if="!isMobile"
        :columns="columns"
        :data-source="list"
        :loading="loading"
        :pagination="pagination"
        row-key="id"
        size="small"
        @change="onTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'activationStatus'">
            <a-tag :color="enabledTagColor(record.activationStatus)">
              {{ record.activationStatus === false ? '停用' : '启用' }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'loginCount'">
            <span v-if="record.loginCount !== null && record.loginCount !== undefined">
              {{ record.loginCount }} 次
            </span>
            <span v-else class="muted">—</span>
          </template>
          <template v-else-if="column.key === 'lastLoginTime'">
            <a-tooltip v-if="record.lastLoginTime" :title="formatTime(record.lastLoginTime)">
              <span>{{ dayjs(record.lastLoginTime).format('MM-DD HH:mm') }}</span>
            </a-tooltip>
            <span v-else class="muted">—</span>
          </template>
          <template v-else-if="column.dataIndex === 'userName'">{{ record.userName || '—' }}</template>
          <template v-else-if="column.dataIndex === 'telephone'">{{ record.telephone || '—' }}</template>
          <template v-else-if="column.key === 'action'">
            <div class="action-cell">
              <a v-permission="'SYSTEM_USER_UPDATE'" @click="openEdit(record)">编辑</a>
              <a-dropdown>
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item v-permission="'SYSTEM_USER_RESETPASSWORD'" key="reset" @click="confirmReset(record)">
                      重置密码
                    </a-menu-item>
                    <a-menu-item v-permission="'SYSTEM_USER_ENABLE'" key="toggle" @click="confirmToggle(record)">
                      {{ record.activationStatus === false ? '启用' : '停用' }}
                    </a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
              <a-tooltip v-if="deleteBlockedReason(record)" :title="deleteBlockedReason(record)">
                <span v-permission="'SYSTEM_USER_DELETE'" class="danger-link action-disabled" aria-disabled="true">删除</span>
              </a-tooltip>
              <a v-else v-permission="'SYSTEM_USER_DELETE'" class="danger-link" @click="confirmRemove(record)">删除</a>
            </div>
          </template>
        </template>
        <template #emptyText>
          <EmptyState :description="emptyText">
            <template #action>
              <a-button v-if="loadError" type="link" @click="fetchList">重新加载</a-button>
              <a-button v-else-if="hasFilter" type="link" @click="resetQuery">清空筛选</a-button>
              <a-button v-else type="primary" @click="openCreate">新建用户</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>

      <template v-else>
        <MobileCardList :items="list" :loading="loading" :empty-description="emptyText">
          <template #item="{ item }">
            <div class="user-card">
              <div class="user-card__head">
                <div class="user-card__title">{{ item.nickName || item.userName || item.loginId }}</div>
                <a-tag :color="item.activationStatus === false ? 'red' : 'green'">
                  {{ item.activationStatus === false ? '停用' : '正常' }}
                </a-tag>
              </div>
              <div class="user-card__meta">{{ item.loginId }} · {{ item.telephone || '未填手机' }}</div>
              <div class="user-card__meta">部门 {{ item.orgName || '—' }} · 角色 {{ item.roleName || '—' }}</div>
              <div class="user-card__meta">最后登录 {{ formatTime(item.lastLoginTime) }}</div>
              <div class="user-card__actions">
                <a v-permission="'SYSTEM_USER_UPDATE'" @click="openEdit(item)">编辑</a>
                <a-dropdown :trigger="['click']" placement="topRight">
                  <a @click.prevent>更多</a>
                  <template #overlay>
                    <a-menu>
                      <a-menu-item v-permission="'SYSTEM_USER_RESETPASSWORD'" key="reset" @click="confirmReset(item)">
                        重置密码
                      </a-menu-item>
                      <a-menu-item v-permission="'SYSTEM_USER_ENABLE'" key="toggle" @click="confirmToggle(item)">
                        {{ item.activationStatus === false ? '启用' : '停用' }}
                      </a-menu-item>
                    </a-menu>
                  </template>
                </a-dropdown>
                <a-tooltip v-if="deleteBlockedReason(item)" :title="deleteBlockedReason(item)">
                  <span v-permission="'SYSTEM_USER_DELETE'" class="danger-link action-disabled" aria-disabled="true">删除</span>
                </a-tooltip>
                <a v-else v-permission="'SYSTEM_USER_DELETE'" class="danger-link" @click="confirmRemove(item)">删除</a>
              </div>
            </div>
          </template>
        </MobileCardList>
        <MobilePager
          :page-num="query.pageNum"
          :page-size="query.pageSize"
          :total="total"
          @change="handleMobilePage"
        />
      </template>
    </div>

    <a-modal
      v-model:open="formVisible"
      :title="editingId ? '编辑用户' : '新建用户'"
      :confirm-loading="formLoading"
      width="640px"
      ok-text="保存"
      @ok="submit"
    >
      <a-form layout="vertical">
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="登录名" required>
              <a-input v-model:value="form.loginId" placeholder="登录账号" :maxlength="50" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="昵称">
              <a-input v-model:value="form.nickName" placeholder="显示名称" :maxlength="50" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="姓名">
              <a-input v-model:value="form.userName" :maxlength="50" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="手机号">
              <a-input v-model:value="form.telephone" placeholder="11 位手机号" :maxlength="11" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="邮箱">
              <a-input v-model:value="form.email" :maxlength="80" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="部门">
              <a-select
                v-model:value="form.orgId"
                allow-clear
                show-search
                option-filter-prop="label"
                placeholder="选择部门"
                :options="orgOptions"
              />
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item label="角色">
              <a-select
                v-model:value="form.roleIds"
                mode="multiple"
                allow-clear
                show-search
                option-filter-prop="label"
                placeholder="选择角色，决定菜单与按钮权限"
                :options="roleOptions"
              />
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item label="账号状态">
              <a-switch v-model:checked="form.activationStatus" checked-children="启用" un-checked-children="停用" />
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
    </a-modal>
  </div>
</template>

<style scoped lang="less">
.toolbar__right {
  margin-left: auto;
}

.muted {
  color: var(--xf-text-2);
}

.danger-link {
  color: var(--xf-danger);
}

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

.action-disabled {
  color: var(--xf-text-3);
  cursor: not-allowed;
}

.user-card {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  font-size: var(--xf-font-sm);
}

.user-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
}

.user-card__title {
  font-weight: 600;
}

.user-card__meta {
  color: var(--xf-text-2);
}

.user-card__actions {
  display: flex;
  gap: var(--xf-gap-xs);
  margin-top: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}
</style>
