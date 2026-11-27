<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { PlusOutlined, QuestionCircleOutlined, ReloadOutlined } from '@ant-design/icons-vue'
import { addRole, deleteRoles, listRoleTree, updateRole, type SystemRole } from '@/apis/systemRole'
import {
  addRoleUsers,
  pageUsersByRole,
  removeRoleUsers,
  type SystemUser
} from '@/apis/systemUser'
import EmptyState from '@/components/EmptyState.vue'
import { useViewport } from '@/composables/useViewport'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'

const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：主表收掉「租户/备注」，成员表收掉「手机号/组织」 */
const { isMobile: isNarrowTable } = useViewport(1200)

const loading = ref(false)
/** 接口失败不当作"还没有角色" */
const loadError = ref(false)
const tree = ref<SystemRole[]>([])
const expandedRowKeys = ref<Array<string | number>>([])

const columns = computed(() => {
  // 手机宽放不下四列：只留名称与操作，操作收进「更多」下拉（6 个动作的表格 390 下会裁字）
  if (isMobile.value) {
    return [
      { title: '角色名称', dataIndex: 'name', ellipsis: true },
      { title: '操作', key: 'action', width: 96 }
    ]
  }
  if (isNarrowTable.value) {
    return [
      { title: '角色名称', dataIndex: 'name', width: 130, ellipsis: true },
      { title: '别名', dataIndex: 'alias', ellipsis: true },
      { title: '类型', key: 'isSysRole', width: 80 },
      { title: '排序', dataIndex: 'sort', width: 60 },
      { title: '操作', key: 'action', width: 200 }
    ]
  }
  return [
    { title: '角色名称', dataIndex: 'name' },
    { title: '别名', dataIndex: 'alias', ellipsis: true },
    { title: '租户', dataIndex: 'tenantName', ellipsis: true },
    { title: '类型', key: 'isSysRole' },
    { title: '排序', dataIndex: 'sort' },
    { title: '备注', dataIndex: 'remark', ellipsis: true },
    { title: '操作', key: 'action', width: 240 }
  ]
})

function flattenRoles(nodes: SystemRole[] = [], depth = 0): Array<{ label: string; value: Id }> {
  const options: Array<{ label: string; value: Id }> = []
  for (const node of nodes) {
    if (node.id !== undefined) options.push({ label: `${'　'.repeat(depth)}${node.name}`, value: node.id })
    if (node.children?.length) options.push(...flattenRoles(node.children, depth + 1))
  }
  return options
}

const parentOptions = computed(() => flattenRoles(tree.value))

function collectKeys(nodes: SystemRole[] = []): Array<string | number> {
  const keys: Array<string | number> = []
  for (const node of nodes) {
    if (node.children?.length && node.id !== undefined) {
      keys.push(node.id as string | number)
      keys.push(...collectKeys(node.children))
    }
  }
  return keys
}

async function fetchTree() {
  loading.value = true
  loadError.value = false
  try {
    const res = await listRoleTree()
    tree.value = res.data ?? []
    expandedRowKeys.value = collectKeys(tree.value)
  } catch (e) {
    tree.value = []
    loadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | null>(null)
const form = reactive({
  name: '',
  alias: '',
  parentId: undefined as Id | undefined,
  sort: 0,
  remark: ''
})

function resetForm() {
  form.name = ''
  form.alias = ''
  form.parentId = undefined
  form.sort = 0
  form.remark = ''
}

function openCreate(parent?: SystemRole) {
  editingId.value = null
  resetForm()
  form.parentId = parent?.id
  form.sort = (parent?.children?.length ?? 0) + 1
  formVisible.value = true
}

function openEdit(record: SystemRole) {
  editingId.value = record.id ?? null
  resetForm()
  form.name = record.name
  form.alias = record.alias ?? ''
  form.parentId = record.parentId
  form.sort = record.sort ?? 0
  form.remark = record.remark ?? ''
  formVisible.value = true
}

async function submit() {
  if (!form.name.trim()) {
    message.warning('角色名称不能为空')
    return
  }
  formLoading.value = true
  try {
    const payload: SystemRole = {
      name: form.name.trim(),
      alias: form.alias.trim() || undefined,
      parentId: form.parentId ?? -1,
      sort: Number(form.sort) || 0,
      remark: form.remark.trim() || undefined
    }
    if (editingId.value) {
      payload.id = editingId.value
      await updateRole(payload)
      message.success('角色已更新')
    } else {
      await addRole(payload)
      message.success('角色已创建')
    }
    formVisible.value = false
    fetchTree()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(record: SystemRole) {
  if (record.isSysRole === true || record.isSysRole === 1) {
    message.warning('系统内置角色不允许删除')
    return
  }
  if (record.children?.length) {
    message.warning('请先删除下级角色')
    return
  }
  if (record.id === undefined) return
  confirmAction({
    title: '删除角色',
    content: `确认删除角色「${record.name}」？已绑定该角色的用户会失去对应权限。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await deleteRoles(String(record.id))
        message.success('角色已删除')
        fetchTree()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function onExpand(expanded: boolean, record: SystemRole) {
  if (record.id === undefined) return
  expandedRowKeys.value = expanded
    ? [...expandedRowKeys.value, record.id as string | number]
    : expandedRowKeys.value.filter((key) => key !== record.id)
}

const memberColumns = computed(() =>
  isNarrowTable.value
    ? [
        { title: '登录账号', dataIndex: 'loginId', width: 110, ellipsis: true },
        { title: '昵称', dataIndex: 'nickName', width: 90, ellipsis: true },
        { title: '手机号', dataIndex: 'telephone', width: 110, ellipsis: true },
        { title: '组织', dataIndex: 'orgName', width: 110, ellipsis: true },
        { title: '状态', key: 'status', width: 70 },
        { title: '操作', key: 'action', width: 90 }
      ]
    : [
        { title: '登录账号', dataIndex: 'loginId', ellipsis: true },
        { title: '昵称', dataIndex: 'nickName', ellipsis: true },
        { title: '手机号', dataIndex: 'telephone', ellipsis: true },
        { title: '组织', dataIndex: 'orgName', ellipsis: true },
        { title: '状态', key: 'status' },
        { title: '创建时间', dataIndex: 'createTime' },
        { title: '操作', key: 'action', width: 90 }
      ]
)

const membersOpen = ref(false)
const memberRole = ref<SystemRole | null>(null)
const members = ref<SystemUser[]>([])
const memberLoading = ref(false)
const memberKeyword = ref('')
const memberPage = reactive({ pageNum: 1, pageSize: 10, total: 0 })

const memberPagination = computed(() => ({
  current: memberPage.pageNum,
  pageSize: memberPage.pageSize,
  total: memberPage.total,
  showSizeChanger: true,
  pageSizeOptions: ['10', '20', '50'],
  showTotal: (total: number) => `共 ${total} 人`
}))

async function fetchMembers() {
  const id = memberRole.value?.id
  if (id === undefined) return
  memberLoading.value = true
  try {
    const res = await pageUsersByRole({
      roleIdEq: id,
      loginId: memberKeyword.value.trim() || undefined,
      pageNum: memberPage.pageNum,
      pageSize: memberPage.pageSize
    })
    members.value = res.data?.list ?? []
    memberPage.total = res.data?.total ?? 0
  } catch (e) {
    members.value = []
    message.error(getErrorMessage(e))
  } finally {
    memberLoading.value = false
  }
}

function openMembers(record: SystemRole) {
  if (record.id === undefined) return
  memberRole.value = record
  memberKeyword.value = ''
  memberPage.pageNum = 1
  membersOpen.value = true
  fetchMembers()
}

function onMemberTableChange(pagination: { current?: number; pageSize?: number }) {
  memberPage.pageNum = pagination.current ?? 1
  memberPage.pageSize = pagination.pageSize ?? 10
  fetchMembers()
}

function searchMembers() {
  memberPage.pageNum = 1
  fetchMembers()
}

function confirmRemoveMember(user: SystemUser) {
  if (memberRole.value?.id === undefined || user.id === undefined) return
  confirmAction({
    title: '移出角色',
    content: `确认将「${user.nickName || user.loginId}」移出角色「${memberRole.value.name}」？`,
    okText: '移出',
    okType: 'danger',
    async onOk() {
      try {
        await removeRoleUsers(memberRole.value!.id!, [user.id!])
        message.success('已移出角色')
        fetchMembers()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

const addOpen = ref(false)
const addLoading = ref(false)
const candidates = ref<SystemUser[]>([])
const candidateLoading = ref(false)
const candidateKeyword = ref('')
const selectedUserIds = ref<Array<string | number>>([])
const candidatePage = reactive({ pageNum: 1, pageSize: 10, total: 0 })

const candidatePagination = computed(() => ({
  current: candidatePage.pageNum,
  pageSize: candidatePage.pageSize,
  total: candidatePage.total,
  showSizeChanger: true,
  pageSizeOptions: ['10', '20', '50'],
  showTotal: (total: number) => `共 ${total} 人`
}))

const candidateRowSelection = computed(() => ({
  selectedRowKeys: selectedUserIds.value,
  onChange: (keys: Array<string | number>) => {
    selectedUserIds.value = keys
  }
}))

async function fetchCandidates() {
  const id = memberRole.value?.id
  if (id === undefined) return
  candidateLoading.value = true
  try {
    const res = await pageUsersByRole({
      roleIdNe: id,
      loginId: candidateKeyword.value.trim() || undefined,
      pageNum: candidatePage.pageNum,
      pageSize: candidatePage.pageSize
    })
    candidates.value = res.data?.list ?? []
    candidatePage.total = res.data?.total ?? 0
  } catch (e) {
    candidates.value = []
    message.error(getErrorMessage(e))
  } finally {
    candidateLoading.value = false
  }
}

function openAddMembers() {
  selectedUserIds.value = []
  candidateKeyword.value = ''
  candidatePage.pageNum = 1
  addOpen.value = true
  fetchCandidates()
}

function onCandidateTableChange(pagination: { current?: number; pageSize?: number }) {
  candidatePage.pageNum = pagination.current ?? 1
  candidatePage.pageSize = pagination.pageSize ?? 10
  fetchCandidates()
}

function searchCandidates() {
  candidatePage.pageNum = 1
  fetchCandidates()
}

async function submitAddMembers() {
  if (memberRole.value?.id === undefined) return
  if (!selectedUserIds.value.length) {
    message.warning('请选择要添加的用户')
    return
  }
  addLoading.value = true
  try {
    await addRoleUsers(memberRole.value.id, selectedUserIds.value as Id[])
    message.success(`已添加 ${selectedUserIds.value.length} 位成员`)
    addOpen.value = false
    fetchMembers()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    addLoading.value = false
  }
}

onMounted(fetchTree)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <span class="xf-help">
          <a-tooltip title="角色决定用户可见菜单与操作按钮。超级管理员、匿名用户为系统内置角色，只能查看不能删除。">
            <a-button type="text" shape="circle" aria-label="角色说明"><QuestionCircleOutlined /></a-button>
          </a-tooltip>
        </span>
        <div class="toolbar__right">
          <a-button v-permission="'SYSTEM_ROLE_ADD'" type="primary" @click="openCreate()">
            <PlusOutlined />
            {{ isMobile ? '新建' : '新建角色' }}
          </a-button>
          <a-button @click="fetchTree" :aria-label="isMobile ? '刷新' : undefined">
            <ReloadOutlined />
            <template v-if="!isMobile">刷新</template>
          </a-button>
        </div>
      </div>

      <a-table
        :columns="columns"
        :data-source="tree"
        :loading="loading"
        :pagination="false"
        :expanded-row-keys="expandedRowKeys"
        row-key="id"
        size="small"
        @expand="onExpand"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'isSysRole'">
            <a-tag v-if="record.isSysRole === true || record.isSysRole === 1" color="orange">系统内置</a-tag>
            <a-tag v-else color="blue">业务角色</a-tag>
          </template>
          <template v-else-if="column.dataIndex === 'remark'">{{ record.remark || '—' }}</template>
          <template v-else-if="column.key === 'action'">
            <a-space v-if="!isMobile">
              <a v-permission="'SYSTEM_ROLE_ADD'" @click="openCreate(record)">新增下级</a>
              <a v-permission="'SYSTEM_ROLE_UPDATE'" @click="openEdit(record)">编辑</a>
              <a-dropdown trigger="click">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item v-permission="'SYSTEM_ROLE_USER'" @click="openMembers(record)">成员</a-menu-item>
                    <a-menu-item
                      v-permission="'SYSTEM_ROLE_DELETE'"
                      :disabled="record.isSysRole === true || record.isSysRole === 1"
                      @click="confirmRemove(record)"
                    >
                      <span class="danger-link">删除</span>
                    </a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
            </a-space>
            <a-dropdown v-else :trigger="['click']">
              <a @click.prevent>更多</a>
              <template #overlay>
                <a-menu>
                  <a-menu-item v-permission="'SYSTEM_ROLE_ADD'" @click="openCreate(record)">新增下级</a-menu-item>
                  <a-menu-item v-permission="'SYSTEM_ROLE_USER'" @click="openMembers(record)">成员</a-menu-item>
                  <a-menu-item v-permission="'SYSTEM_ROLE_UPDATE'" @click="openEdit(record)">编辑</a-menu-item>
                  <a-menu-item
                    v-permission="'SYSTEM_ROLE_DELETE'"
                    :disabled="record.isSysRole === true || record.isSysRole === 1"
                    @click="confirmRemove(record)"
                  >
                    <span class="danger-link">删除</span>
                  </a-menu-item>
                </a-menu>
              </template>
            </a-dropdown>
          </template>
        </template>
        <template #emptyText>
          <EmptyState
            :description="
              loadError ? '角色树暂时取不到，稍后重试' : '还没有角色，权限按角色分配'
            "
          >
            <template #action>
              <a-button v-if="loadError" type="link" @click="fetchTree">重新加载</a-button>
              <a-button v-else type="primary" @click="openCreate()">新建角色</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>
    </div>

    <a-modal
      v-model:open="formVisible"
      :title="editingId ? '编辑角色' : '新建角色'"
      :confirm-loading="formLoading"
      width="640px"
      ok-text="保存"
      @ok="submit"
    >
      <a-form layout="vertical">
        <a-form-item label="角色名称" required>
          <a-input v-model:value="form.name" placeholder="例如：坐席组长" :maxlength="50" />
        </a-form-item>
        <a-form-item label="角色别名">
          <a-input v-model:value="form.alias" placeholder="英文标识，用于代码鉴权，例如 team_leader" :maxlength="50" />
        </a-form-item>
        <a-form-item label="上级角色">
          <a-select
            v-model:value="form.parentId"
            allow-clear
            show-search
            option-filter-prop="label"
            placeholder="不选则为顶级角色"
            :options="parentOptions"
          />
        </a-form-item>
        <a-form-item label="排序">
          <a-input-number class="xf-w-160" v-model:value="form.sort" :min="0" :max="9999" />
        </a-form-item>
        <a-form-item label="备注">
          <a-textarea v-model:value="form.remark" :rows="3" :maxlength="200" show-count />
        </a-form-item>
      </a-form>
    </a-modal>

    <a-drawer
      v-model:open="membersOpen"
      :width="isMobile ? '100%' : 720"
      :title="`角色成员 · ${memberRole?.name ?? ''}`"
      destroy-on-close
    >
      <div class="toolbar member-toolbar">
        <a-input-search
          v-model:value="memberKeyword"
          allow-clear
          placeholder="按登录账号搜索"
          class="xf-max-w-260"
          @search="searchMembers"
        />
        <a-button v-permission="'SYSTEM_ROLE_ADDUSER'" type="primary" @click="openAddMembers">添加成员</a-button>
      </div>
      <a-table
        :columns="memberColumns"
        :data-source="members"
        :loading="memberLoading"
        :pagination="memberPagination"
        row-key="id"
        size="small"
        @change="onMemberTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'status'">
            <a-tag :color="record.activationStatus === false ? 'default' : 'green'">
              {{ record.activationStatus === false ? '停用' : '正常' }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'action'">
            <a v-permission="'SYSTEM_ROLE_DELUSER'" class="danger-link" @click="confirmRemoveMember(record)">移出</a>
          </template>
        </template>
        <template #emptyText>
          <EmptyState description="该角色还没有成员" />
        </template>
      </a-table>
    </a-drawer>

    <a-drawer
      v-model:open="addOpen"
      :title="`添加成员 · ${memberRole?.name ?? ''}`"
      :width="isMobile ? '100%' : 640"
      destroy-on-close
    >
      <a-alert
        type="info"
        show-icon
        :message="`已选择 ${selectedUserIds.length} 位用户；只提交当前勾选，跨页后需重新选择。`"
        class="xf-mb-sm"
      />
      <div class="toolbar member-toolbar">
        <a-input-search
          v-model:value="candidateKeyword"
          allow-clear
          placeholder="按登录账号搜索"
          class="xf-max-w-260"
          @search="searchCandidates"
        />
      </div>
      <a-table
        :columns="memberColumns.slice(0, 5)"
        :data-source="candidates"
        :loading="candidateLoading"
        :pagination="candidatePagination"
        :row-selection="candidateRowSelection"
        row-key="id"
        size="small"
        @change="onCandidateTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'status'">
            <a-tag :color="record.activationStatus === false ? 'default' : 'green'">
              {{ record.activationStatus === false ? '停用' : '正常' }}
            </a-tag>
          </template>
        </template>
        <template #emptyText>
          <EmptyState description="没有可添加的用户" />
        </template>
      </a-table>
      <template #footer>
        <div class="xf-drawer-footer">
          <a-button @click="addOpen = false">取消</a-button>
          <a-button type="primary" :loading="addLoading" @click="submitAddMembers">添加</a-button>
        </div>
      </template>
    </a-drawer>
  </div>
</template>

<style scoped lang="less">
.toolbar {
  align-items: center;
}

.member-toolbar {
  display: flex;
  justify-content: space-between;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap);
}

.danger-link {
  color: var(--xf-danger);

  &.disabled {
    color: var(--xf-text-2);
    cursor: not-allowed;
  }
}
</style>
