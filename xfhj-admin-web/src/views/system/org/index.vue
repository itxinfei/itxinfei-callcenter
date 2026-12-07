<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { confirmAction } from '@/utils/confirm'
import { PlusOutlined, QuestionCircleOutlined, ReloadOutlined } from '@ant-design/icons-vue'
import { addOrg, deleteOrgs, listChildOrg, listTopOrg, updateOrg, type SystemOrg } from '@/apis/systemOrg'
import EmptyState from '@/components/EmptyState.vue'
import { getErrorMessage } from '@/utils/error'
import { useViewport } from '@/composables/useViewport'
import type { Id } from '@/apis/types'

const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：树表只留机构名称/类型/联系电话/操作，其余去详情看 */
const { isMobile: isNarrowTable } = useViewport(1200)

const loading = ref(false)
/** 接口失败不当作"还没有组织机构" */
const loadError = ref(false)
const tree = ref<SystemOrg[]>([])
const expandedRowKeys = ref<Array<string | number>>([])

const typeOptions = [
  { label: '公司', value: 1 },
  { label: '部门', value: 2 },
  { label: '小组', value: 3 }
]

const columns = computed(() => {
  // 手机宽只留机构名称 + 类型 + 操作（操作收进「更多」，三个文字链在 390 下会裁字）
  if (isMobile.value) {
    return [
      { title: '机构名称', dataIndex: 'name', ellipsis: true },
      { title: '类型', key: 'type', width: 70 },
      { title: '操作', key: 'action', width: 90 }
    ]
  }
  if (isNarrowTable.value) {
    return [
      { title: '机构名称', dataIndex: 'name', width: 150, ellipsis: true },
      { title: '类型', key: 'type', width: 80 },
      { title: '联系电话', dataIndex: 'contactPhone', width: 120 },
      { title: '操作', key: 'action', width: 170 }
    ]
  }
  return [
    { title: '机构名称', dataIndex: 'name' },
    { title: '编码', dataIndex: 'code' },
    { title: '类型', key: 'type' },
    { title: '负责人', key: 'head' },
    { title: '联系人', key: 'contact' },
    { title: '联系电话', dataIndex: 'contactPhone' },
    { title: '排序', dataIndex: 'sort' },
    { title: '操作', key: 'action', width: 190 }
  ]
})

function typeLabel(value?: number) {
  return typeOptions.find((item) => item.value === value)?.label ?? '—'
}

function flattenOrg(nodes: SystemOrg[] = [], depth = 0): Array<{ label: string; value: Id }> {
  const options: Array<{ label: string; value: Id }> = []
  for (const node of nodes) {
    if (node.id !== undefined) options.push({ label: `${'　'.repeat(depth)}${node.name}`, value: node.id })
    if (node.children?.length) options.push(...flattenOrg(node.children, depth + 1))
  }
  return options
}

const parentOptions = computed(() => flattenOrg(tree.value))

function collectKeys(nodes: SystemOrg[] = []): Array<string | number> {
  const keys: Array<string | number> = []
  for (const node of nodes) {
    if (node.children?.length && node.id !== undefined) {
      keys.push(node.id as string | number)
      keys.push(...collectKeys(node.children))
    }
  }
  return keys
}

async function loadChildren(rows: SystemOrg[]): Promise<SystemOrg[]> {
  const result: SystemOrg[] = []
  for (const row of rows) {
    if (row.hasChildren && row.id !== undefined) {
      const res = await listChildOrg(row.id)
      const children = await loadChildren(res.data ?? [])
      result.push({ ...row, children: children.length ? children : undefined })
    } else {
      result.push({ ...row, children: undefined })
    }
  }
  return result
}

async function fetchTree() {
  loading.value = true
  loadError.value = false
  try {
    const res = await listTopOrg()
    tree.value = await loadChildren(res.data ?? [])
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
const editSnapshot = ref<SystemOrg | null>(null)
const form = reactive({
  name: '',
  code: '',
  parentId: undefined as Id | undefined,
  type: 1 as number,
  sort: 0,
  headName: '',
  headPhone: '',
  contactName: '',
  contactPhone: '',
  address: '',
  remark: ''
})

function resetForm() {
  form.name = ''
  form.code = ''
  form.parentId = undefined
  form.type = 1
  form.sort = 0
  form.headName = ''
  form.headPhone = ''
  form.contactName = ''
  form.contactPhone = ''
  form.address = ''
  form.remark = ''
}

function openCreate(parent?: SystemOrg) {
  editingId.value = null
  editSnapshot.value = null
  resetForm()
  form.parentId = parent?.id
  form.type = parent?.type ?? 2
  form.sort = (parent?.children?.length ?? 0) + 1
  formVisible.value = true
}

function openEdit(record: SystemOrg) {
  editingId.value = record.id ?? null
  editSnapshot.value = record
  resetForm()
  form.name = record.name
  form.code = record.code
  form.parentId = record.parentId
  form.type = record.type ?? 2
  form.sort = record.sort ?? 0
  form.headName = record.headName ?? ''
  form.headPhone = record.headPhone ?? ''
  form.contactName = record.contactName ?? ''
  form.contactPhone = record.contactPhone ?? ''
  form.address = record.address ?? ''
  form.remark = record.remark ?? ''
  formVisible.value = true
}

function validate() {
  if (!form.name.trim()) return '机构名称不能为空'
  if (!form.code.trim()) return '机构编码不能为空'
  if (form.headPhone && !/^1\d{10}$/.test(form.headPhone.trim())) return '负责人手机号格式不正确'
  if (form.contactPhone && !/^1\d{10}$/.test(form.contactPhone.trim())) return '联系人手机号格式不正确'
  return ''
}

async function submit() {
  const error = validate()
  if (error) {
    message.warning(error)
    return
  }
  formLoading.value = true
  try {
    const payload: SystemOrg = {
      name: form.name.trim(),
      code: form.code.trim(),
      parentId: form.parentId ?? -1,
      type: form.type,
      sort: Number(form.sort) || 0,
      headName: form.headName.trim() || undefined,
      headPhone: form.headPhone.trim() || undefined,
      contactName: form.contactName.trim() || undefined,
      contactPhone: form.contactPhone.trim() || undefined,
      address: form.address.trim() || undefined,
      remark: form.remark.trim() || undefined
    }
    if (editingId.value) {
      payload.id = editingId.value
      if (editSnapshot.value?.ancestorId) payload.ancestorId = editSnapshot.value.ancestorId
      await updateOrg(payload)
      message.success('机构已更新')
    } else {
      await addOrg(payload)
      message.success('机构已创建')
    }
    formVisible.value = false
    fetchTree()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(record: SystemOrg) {
  if (record.children?.length || record.hasChildren) {
    message.warning('请先删除下级机构')
    return
  }
  if (record.id === undefined) return
  confirmAction({
    title: '删除机构',
    content: `确认删除「${record.name}」？该机构下的用户会失去部门归属。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await deleteOrgs(String(record.id))
        message.success('机构已删除')
        fetchTree()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function onExpand(expanded: boolean, record: SystemOrg) {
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
        <span class="xf-help">
          <a-tooltip title="组织树是用户归属与数据权限的基础。编码在租户内应保持唯一，上级机构删除前必须先清空下级。">
            <a-button type="text" shape="circle" aria-label="组织说明"><QuestionCircleOutlined /></a-button>
          </a-tooltip>
        </span>
        <div class="toolbar__right">
          <a-button v-permission="'SYSTEM_ORG_ADD'" type="primary" @click="openCreate()">
            <PlusOutlined />
            新建机构
          </a-button>
          <a-button @click="fetchTree">
            <ReloadOutlined />
            刷新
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
          <template v-if="column.key === 'type'">
            <a-tag :color="record.type === 1 ? 'blue' : 'green'">{{ typeLabel(record.type) }}</a-tag>
          </template>
          <template v-else-if="column.key === 'head'">
            <div>{{ record.headName || '—' }}</div>
          </template>
          <template v-else-if="column.key === 'contact'">
            <div>{{ record.contactName || '—' }}</div>
          </template>
          <template v-else-if="column.dataIndex === 'contactPhone'">{{ record.contactPhone || '—' }}</template>
          <template v-else-if="column.key === 'action'">
            <a-space v-if="!isMobile">
              <a v-permission="'SYSTEM_ORG_ADD'" @click="openCreate(record)">新增下级</a>
              <a v-permission="'SYSTEM_ORG_UPDATE'" @click="openEdit(record)">编辑</a>
              <a-dropdown :trigger="['click']">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item v-permission="'SYSTEM_ORG_DELETE'" @click="confirmRemove(record)">
                      <span class="danger-link">删除</span>
                    </a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
            </a-space>
            <a-space v-else>
              <a v-permission="'SYSTEM_ORG_ADD'" @click="openCreate(record)">新增下级</a>
              <a-dropdown :trigger="['click']" placement="topRight">
                <a @click.prevent>更多</a>
                <template #overlay>
                  <a-menu>
                    <a-menu-item v-permission="'SYSTEM_ORG_UPDATE'" @click="openEdit(record)">编辑</a-menu-item>
                    <a-menu-item v-permission="'SYSTEM_ORG_DELETE'" @click="confirmRemove(record)">
                      <span class="danger-link">删除</span>
                    </a-menu-item>
                  </a-menu>
                </template>
              </a-dropdown>
            </a-space>
          </template>
        </template>
        <template #emptyText>
          <EmptyState
            :description="
              loadError ? '组织机构树暂时取不到，稍后重试' : '还没有组织机构，先建一个根机构往下挂'
            "
          >
            <template #action>
              <a-button v-if="loadError" type="link" @click="fetchTree">重新加载</a-button>
              <a-button v-else type="primary" @click="openCreate()">新建机构</a-button>
            </template>
          </EmptyState>
        </template>
      </a-table>
    </div>

    <a-drawer
      v-model:open="formVisible"
      :title="editingId ? '编辑机构' : '新建机构'"
      :width="isMobile ? '100%' : 720"
      destroy-on-close
    >
      <a-form layout="vertical">
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="机构名称" required>
              <a-input v-model:value="form.name" placeholder="例如：客服一组" :maxlength="50" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="机构编码" required>
              <a-input v-model:value="form.code" placeholder="租户内唯一，例如 CS01" :maxlength="50" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="上级机构">
              <a-select
                v-model:value="form.parentId"
                allow-clear
                show-search
                option-filter-prop="label"
                placeholder="不选则为顶级机构"
                :options="parentOptions"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="机构类型">
              <a-select v-model:value="form.type" :options="typeOptions" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="负责人">
              <a-input v-model:value="form.headName" :maxlength="30" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="负责人手机">
              <a-input v-model:value="form.headPhone" :maxlength="11" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="联系人">
              <a-input v-model:value="form.contactName" :maxlength="30" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="联系人手机">
              <a-input v-model:value="form.contactPhone" :maxlength="11" />
            </a-form-item>
          </a-col>
          <a-col :span="24">
            <a-form-item label="地址">
              <a-input v-model:value="form.address" :maxlength="120" />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item label="排序">
              <a-input-number class="xf-w-full" v-model:value="form.sort" :min="0" :max="9999" />
            </a-form-item>
          </a-col>
          <a-col :span="16">
            <a-form-item label="备注">
              <a-input v-model:value="form.remark" :maxlength="200" />
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <a-button @click="formVisible = false">取消</a-button>
          <a-button type="primary" :loading="formLoading" @click="submit">保存</a-button>
        </div>
      </template>
    </a-drawer>
  </div>
</template>

<style scoped lang="less">
.toolbar {
  align-items: center;
}

.muted {
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
}

.danger-link {
  color: var(--xf-danger);
}
</style>
