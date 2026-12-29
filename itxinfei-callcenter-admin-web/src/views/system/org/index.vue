<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Plus, QuestionFilled, Refresh } from '@element-plus/icons-vue'
import { addOrg, deleteOrgs, listChildOrg, listTopOrg, updateOrg, type SystemOrg } from '@/apis/systemOrg'
import EmptyState from '@/components/EmptyState.vue'
import { getErrorMessage } from '@/utils/error'
import { useViewport } from '@/composables/useViewport'
import type { Id } from '@/apis/types'
import { xfTagType } from '@/consts/status'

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
          <el-tooltip content="组织树是用户归属与数据权限的基础。编码在租户内应保持唯一，上级机构删除前必须先清空下级。">
            <el-button type="text" circle aria-label="组织说明"><QuestionFilled /></el-button>
          </el-tooltip>
        </span>
        <div class="toolbar__right">
          <el-button v-permission="'SYSTEM_ORG_ADD'" type="primary" @click="openCreate()">
            <Plus />
            新建机构
          </el-button>
          <el-button @click="fetchTree">
            <Refresh />
            刷新
          </el-button>
        </div>
      </div>

      <el-table :data="tree" v-loading="loading" :expand-row-keys="expandedRowKeys" row-key="id" size="small" @expand-change="onExpand">
<el-table-column v-if="isMobile" prop="name" label="机构名称" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isMobile" label="类型" width="70">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.type === 1 ? 'blue' : 'green')">{{ typeLabel(row.type) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isMobile" label="操作" width="90">
        <template #default="{ row }">
        <div class="action-cell">
        <a v-permission="'SYSTEM_ORG_ADD'" @click="openCreate(row)">新增下级</a>
        <a v-permission="'SYSTEM_ORG_UPDATE'" @click="openEdit(row)">编辑</a>
        <a v-permission="'SYSTEM_ORG_DELETE'" class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable && !isMobile" prop="name" label="机构名称" width="150" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable && !isMobile" label="类型" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.type === 1 ? 'blue' : 'green')">{{ typeLabel(row.type) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable && !isMobile" prop="contactPhone" label="联系电话" width="120">
        <template #default="{ row }">
        {{ row.contactPhone || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable && !isMobile" label="操作" width="170">
        <template #default="{ row }">
        <div class="action-cell">
        <a v-permission="'SYSTEM_ORG_ADD'" @click="openCreate(row)">新增下级</a>
        <a v-permission="'SYSTEM_ORG_UPDATE'" @click="openEdit(row)">编辑</a>
        <a v-permission="'SYSTEM_ORG_DELETE'" class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isMobile) && !isNarrowTable" prop="name" label="机构名称">
        </el-table-column>
        <el-table-column v-if="!(isMobile) && !isNarrowTable" prop="code" label="编码">
        </el-table-column>
        <el-table-column v-if="!(isMobile) && !isNarrowTable" label="类型">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.type === 1 ? 'blue' : 'green')">{{ typeLabel(row.type) }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isMobile) && !isNarrowTable" label="负责人">
        <template #default="{ row }">
        <div>{{ row.headName || '—' }}</div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isMobile) && !isNarrowTable" label="联系人">
        <template #default="{ row }">
        <div>{{ row.contactName || '—' }}</div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isMobile) && !isNarrowTable" prop="contactPhone" label="联系电话">
        <template #default="{ row }">
        {{ row.contactPhone || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-if="!(isMobile) && !isNarrowTable" prop="sort" label="排序">
        </el-table-column>
        <el-table-column v-if="!(isMobile) && !isNarrowTable" label="操作" width="190">
        <template #default="{ row }">
        <div class="action-cell">
        <a v-permission="'SYSTEM_ORG_ADD'" @click="openCreate(row)">新增下级</a>
        <a v-permission="'SYSTEM_ORG_UPDATE'" @click="openEdit(row)">编辑</a>
        <a v-permission="'SYSTEM_ORG_DELETE'" class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState
        :description="
 loadError ? '组织机构树暂时取不到，稍后重试' : '还没有组织机构，先建一个根机构往下挂'
        "
        >
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchTree">重新加载</el-button>
        <el-button v-else type="primary" @click="openCreate()">新建机构</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
    </div>

    <el-drawer
 v-model="formVisible"
      :title="editingId ? '编辑机构' : '新建机构'"
      :size="isMobile ? '100%' : 720"
 destroy-on-close
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="机构名称" required>
              <el-input v-model="form.name" placeholder="例如：客服一组" :maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="机构编码" required>
              <el-input v-model="form.code" placeholder="租户内唯一，例如 CS01" :maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="上级机构">
              <el-select
 v-model="form.parentId"
 clearable
 filterable
 placeholder="不选则为顶级机构"
                
              >
<el-option v-for="(opt, optIdx) in parentOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="机构类型">
              <el-select v-model="form.type"  >
<el-option v-for="(opt, optIdx) in typeOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="负责人">
              <el-input v-model="form.headName" :maxlength="30" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="负责人手机">
              <el-input v-model="form.headPhone" :maxlength="11" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系人">
              <el-input v-model="form.contactName" :maxlength="30" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系人手机">
              <el-input v-model="form.contactPhone" :maxlength="11" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="地址">
              <el-input v-model="form.address" :maxlength="120" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="排序">
              <el-input-number class="xf-w-full" v-model="form.sort" :min="0" :max="9999" />
            </el-form-item>
          </el-col>
          <el-col :span="16">
            <el-form-item label="备注">
              <el-input v-model="form.remark" :maxlength="200" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="xf-drawer-footer">
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
        </div>
      </template>
    </el-drawer>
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

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}
</style>
