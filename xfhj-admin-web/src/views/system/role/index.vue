<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message, Modal } from 'ant-design-vue'
import { PlusOutlined, ReloadOutlined } from '@ant-design/icons-vue'
import { addRole, deleteRoles, listRoleTree, updateRole, type SystemRole } from '@/apis/systemRole'
import EmptyState from '@/components/EmptyState.vue'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'

const loading = ref(false)
const tree = ref<SystemRole[]>([])
const expandedRowKeys = ref<Array<string | number>>([])

const columns = [
  { title: '角色名称', dataIndex: 'name', width: 220 },
  { title: '别 名', dataIndex: 'alias', width: 160, ellipsis: true },
  { title: '租户', dataIndex: 'tenantName', width: 130, ellipsis: true },
  { title: '类型', key: 'isSysRole', width: 100 },
  { title: '排序', dataIndex: 'sort', width: 80 },
  { title: '备注', dataIndex: 'remark', width: 260, ellipsis: true },
  { title: '操作', key: 'action', width: 200, fixed: 'right' as const }
]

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
  try {
    const res = await listRoleTree()
    tree.value = res.data ?? []
    expandedRowKeys.value = collectKeys(tree.value)
  } catch (e) {
    tree.value = []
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
  Modal.confirm({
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

onMounted(fetchTree)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <a-alert
          type="info"
          show-icon
          message="角色决定用户可见菜单与操作按钮。超级管理员、匿名用户为系统内置角色，只能查看不能删除。"
          style="flex: 1; min-width: 240px"
        />
        <a-button v-permission="'SYSTEM_ROLE_ADD'" type="primary" @click="openCreate()">
          <PlusOutlined />
          新建角色
        </a-button>
        <a-button @click="fetchTree">
          <ReloadOutlined />
          刷新
        </a-button>
      </div>

      <a-table
        :columns="columns"
        :data-source="tree"
        :loading="loading"
        :pagination="false"
        :expanded-row-keys="expandedRowKeys"
        row-key="id"
        size="middle"
        :scroll="{ x: 1100 }"
        @expand="onExpand"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'isSysRole'">
            <a-tag v-if="record.isSysRole === true || record.isSysRole === 1" color="orange">系统内置</a-tag>
            <a-tag v-else color="blue">业务角色</a-tag>
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a v-permission="'SYSTEM_ROLE_ADD'" @click="openCreate(record)">新增下级</a>
              <a v-permission="'SYSTEM_ROLE_UPDATE'" @click="openEdit(record)">编辑</a>
              <a
                v-permission="'SYSTEM_ROLE_DELETE'"
                class="danger-link"
                :class="{ disabled: record.isSysRole === true || record.isSysRole === 1 }"
                @click="confirmRemove(record)"
              >
                删除
              </a>
            </a-space>
          </template>
        </template>
        <template #emptyText>
          <EmptyState description="还没有角色" />
        </template>
      </a-table>
    </div>

    <a-modal
      v-model:open="formVisible"
      :title="editingId ? '编辑角色' : '新建角色'"
      :confirm-loading="formLoading"
      width="560px"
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
          <a-input-number v-model:value="form.sort" :min="0" :max="9999" style="width: 160px" />
        </a-form-item>
        <a-form-item label="备注">
          <a-textarea v-model:value="form.remark" :rows="3" :maxlength="200" show-count />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<style scoped lang="less">
.toolbar {
  align-items: center;
}

.danger-link {
  color: #dc2626;

  &.disabled {
    color: var(--xf-text-secondary);
    cursor: not-allowed;
  }
}
</style>
