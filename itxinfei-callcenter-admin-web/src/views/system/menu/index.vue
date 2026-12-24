<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Plus, QuestionFilled, Refresh, Search } from '@element-plus/icons-vue'
import {
  FUNCTION_TYPE_OPTIONS,
  addFunction,
  deleteFunctions,
  generateFunctions,
  hideFunction,
  listFunctions,
  listMenuClients,
  listRoleFunctions,
  listRoleTopMenus,
  saveRoleFunctions,
  updateFunction,
  type FunctionType,
  type MenuClient,
  type SystemFunction
} from '@/apis/systemMenu'
import { listRoleTree, type SystemRole } from '@/apis/systemRole'
import EmptyState from '@/components/EmptyState.vue'
import { useViewport } from '@/composables/useViewport'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import { xfTagType } from '@/consts/status'

const { isMobile } = useViewport()
/** 七列固定宽合计 1066，视口要 ≥1340 才放得下，故断点取 1400 */
const { isMobile: isNarrowTable } = useViewport(1400)

const loading = ref(false)
const menuClients = ref<MenuClient[]>([])
const clientId = ref<Id | null>(null)
const allTree = ref<SystemFunction[]>([])
const expandedRowKeys = ref<Array<string | number>>([])
const keyword = ref('')
/** 加载失败与"真的没有功能点"要分开说，否则 401 会被当成空库去建一级菜单 */
const loadError = ref(false)
const activeTab = ref('function')


function normalizeKey(value: Id | undefined) {
  return value === undefined ? '' : String(value)
}

function typeMeta(value: FunctionType) {
  return FUNCTION_TYPE_OPTIONS.find((item) => item.value === value) ?? FUNCTION_TYPE_OPTIONS[0]
}

function displayName(row: SystemFunction) {
  return row.alias?.trim() ? `${row.alias} / ${row.functionName}` : row.functionName
}


async function loadChildren(rows: SystemFunction[]): Promise<SystemFunction[]> {
  return Promise.all(
    rows.map(async (row) => {
      if (!row.hasChildren || row.id === undefined || clientId.value === null) {
        return { ...row, children: undefined }
      }
      const res = await listFunctions(clientId.value, row.id)
      const children = await loadChildren(res.data ?? [])
      return { ...row, children: children.length ? children : undefined }
    })
  )
}

async function fetchMenus() {
  loading.value = true
  loadError.value = false
  try {
    const clients = await listMenuClients()
    menuClients.value = clients.data ?? []
    clientId.value = menuClients.value[0]?.id ?? null
    if (clientId.value === null) {
      allTree.value = []
      return
    }
    const roots = await listFunctions(clientId.value)
    allTree.value = await loadChildren(roots.data ?? [])
    expandedRowKeys.value = allTree.value
      .filter((row) => row.children?.length && row.id !== undefined)
      .map((row) => row.id as string | number)
  } catch (e) {
    allTree.value = []
    loadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    loading.value = false
  }
}

function filterTree(rows: SystemFunction[], text: string): SystemFunction[] {
  if (!text) return rows
  const lower = text.toLowerCase()
  const result: SystemFunction[] = []
  for (const row of rows) {
    const children = row.children ? filterTree(row.children, text) : []

    const selfMatched =
      row.functionName.toLowerCase().includes(lower) ||
      (row.alias ?? '').toLowerCase().includes(lower) ||
      row.code.toLowerCase().includes(lower) ||
      (row.url ?? '').toLowerCase().includes(lower)
    if (selfMatched || children.length) {
      result.push({ ...row, children: children.length ? children : undefined })
    }
  }
  return result
}

const displayTree = computed(() => filterTree(allTree.value, keyword.value.trim()))

function collectParentMap(rows: SystemFunction[] = [], parent?: SystemFunction): Record<string, string> {
  const map: Record<string, string> = {}
  for (const row of rows) {
    if (row.id !== undefined && parent?.id !== undefined) map[String(row.id)] = String(parent.id)
    if (row.children?.length) Object.assign(map, collectParentMap(row.children, row))
  }
  return map
}

const parentMap = computed(() => collectParentMap(allTree.value))

function flattenOptions(rows: SystemFunction[] = [], depth = 0): Array<{ label: string; value: Id }> {
  const options: Array<{ label: string; value: Id }> = []
  for (const row of rows) {
    if (row.id !== undefined) {
      options.push({ label: `${'　'.repeat(depth)}${displayName(row)}`, value: row.id })
    }
    if (row.children?.length) options.push(...flattenOptions(row.children, depth + 1))
  }
  return options
}

const parentOptions = computed(() => {
  const exclude = editingId.value === null ? new Set<string>() : collectSubtreeKeys(editSnapshot.value)
  return flattenOptions(allTree.value).filter((option) => !exclude.has(String(option.value)))
})

function collectSubtreeKeys(row: SystemFunction | null): Set<string> {
  const keys = new Set<string>()
  if (!row) return keys
  if (row.id !== undefined) keys.add(String(row.id))
  for (const child of row.children ?? []) {
    for (const key of collectSubtreeKeys(child)) keys.add(key)
  }
  return keys
}

const formVisible = ref(false)
const formLoading = ref(false)
const editingId = ref<Id | null>(null)
const editSnapshot = ref<SystemFunction | null>(null)
const form = reactive({
  parentId: undefined as Id | undefined,
  functionName: '',
  alias: '',
  code: '',
  functionType: 1 as FunctionType,
  url: '',
  route: '',
  icon: '',
  target: '_self',
  sort: 0,
  isHide: false,
  remark: ''
})

function resetForm() {
  form.parentId = undefined
  form.functionName = ''
  form.alias = ''
  form.code = ''
  form.functionType = 1
  form.url = ''
  form.route = ''
  form.icon = ''
  form.target = '_self'
  form.sort = 0
  form.isHide = false
  form.remark = ''
}

function openCreate(parent?: SystemFunction) {
  if (clientId.value === null) {
    message.warning('菜单客户端尚未加载')
    return
  }
  editingId.value = null
  editSnapshot.value = null
  resetForm()
  form.parentId = parent?.id
  form.sort = (parent?.children?.length ?? 0) + 1
  formVisible.value = true
}

function openEdit(row: SystemFunction) {
  editingId.value = row.id ?? null
  editSnapshot.value = row
  resetForm()
  form.parentId = row.parentId === -1 || row.parentId === undefined ? undefined : row.parentId
  form.functionName = row.functionName
  form.alias = row.alias ?? ''
  form.code = row.code
  form.functionType = row.functionType
  form.url = row.url ?? ''
  form.route = row.route ?? ''
  form.icon = row.icon ?? ''
  form.target = row.target ?? '_self'
  form.sort = row.sort ?? 0
  form.isHide = Boolean(row.isHide)
  form.remark = row.remark ?? ''
  formVisible.value = true
}

function validate() {
  if (!form.functionName.trim()) return '功能名称不能为空'
  if (!form.code.trim()) return '功能编码不能为空'
  if (!/^[A-Za-z0-9_]{2,50}$/.test(form.code.trim())) return '编码只能包含字母、数字和下划线，长度 2-50'
  if (Number(form.sort) < 0) return '排序不能小于 0'
  return ''
}

async function submit() {
  const error = validate()
  if (error) {
    message.warning(error)
    return
  }
  if (clientId.value === null) return
  formLoading.value = true
  try {
    const payload: SystemFunction = {
      clientId: clientId.value,
      functionName: form.functionName.trim(),
      alias: form.alias.trim() || undefined,
      code: form.code.trim(),
      parentId: form.parentId ?? -1,
      functionType: form.functionType,
      url: form.url.trim() || undefined,
      route: form.route.trim() || undefined,
      icon: form.icon.trim() || undefined,
      target: form.target.trim() || '_self',
      sort: Number(form.sort) || 0,
      isHide: form.isHide,
      remark: form.remark.trim() || undefined
    }
    if (editingId.value) {
      payload.id = editingId.value
      if (editSnapshot.value?.ancestorId) payload.ancestorId = editSnapshot.value.ancestorId
      await updateFunction(payload)
      message.success('功能节点已更新')
    } else {
      await addFunction(payload)
      message.success('功能节点已创建')
    }
    formVisible.value = false
    await fetchMenus()
    await refreshPermissionTree()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    formLoading.value = false
  }
}

function confirmRemove(row: SystemFunction) {
  if (row.children?.length || row.hasChildren) {
    message.warning('请先删除下级节点')
    return
  }
  if (row.id === undefined) return
  confirmAction({
    title: '删除功能节点',
    content: `确认删除「${displayName(row)}」？角色已绑定的该功能权限会一并清理。`,
    okText: '删除',
    okType: 'danger',
    async onOk() {
      try {
        await deleteFunctions(String(row.id))
        message.success('功能节点已删除')
        await fetchMenus()
        await refreshPermissionTree()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

async function toggleHide(row: SystemFunction) {
  if (row.id === undefined) return
  try {
    await hideFunction(row.id, !row.isHide)
    row.isHide = !row.isHide
    message.success(row.isHide ? '已隐藏' : '已显示')
  } catch (e) {
    message.error(getErrorMessage(e))
  }
}

function confirmGenerate() {
  confirmAction({
    title: '同步功能点',
    content: '将扫描后端 @Function 注解，把缺失的菜单/按钮/接口写入功能表。已有节点不会删除。',
    okText: '同步',
    async onOk() {
      try {
        await generateFunctions()
        message.success('功能点已同步')
        await fetchMenus()
        await refreshPermissionTree()
      } catch (e) {
        message.error(getErrorMessage(e))
      }
    }
  })
}

function onExpand(expanded: boolean, row: SystemFunction) {
  if (row.id === undefined) return
  expandedRowKeys.value = expanded
    ? [...expandedRowKeys.value, row.id as string | number]
    : expandedRowKeys.value.filter((key) => key !== row.id)
}

const roles = ref<SystemRole[]>([])
const selectedRoleId = ref<Id | null>(null)
const selectedRole = computed(() => flattenRoles(roles.value).find((item) => item.value === selectedRoleId.value)?.role ?? null)
const roleOptions = computed(() => flattenRoles(roles.value).map((item) => ({ label: item.label, value: item.value })))
const isRootRole = computed(() => selectedRole.value?.alias === 'root')

interface RoleNodeOption {
  label: string
  value: Id
  role: SystemRole
}

function flattenRoles(rows: SystemRole[] = [], depth = 0): RoleNodeOption[] {
  const options: RoleNodeOption[] = []
  for (const role of rows) {
    if (role.id !== undefined) options.push({ label: `${'　'.repeat(depth)}${role.name}`, value: role.id, role })
    if (role.children?.length) options.push(...flattenRoles(role.children, depth + 1))
  }
  return options
}

const permissionLoading = ref(false)
const savingRole = ref(false)
/** Element Plus 树的勾选状态由实例管理，换角色后要手动同步 */
const permissionTreeRef = ref<{ setCheckedKeys: (keys: Array<string | number>) => void } | null>(null)
const checkedFunctionKeys = ref<string[]>([])
const checkedTopMenus = ref<string[]>([])
const permissionTree = computed(() => buildPermissionNodes(allTree.value))
const topMenuOptions = computed(() =>
  menuClients.value.flatMap((client) =>
    (client.children ?? []).map((menu) => ({ label: `${client.name} / ${menu.name}`, value: String(menu.id) }))
  )
)

function buildPermissionNodes(rows: SystemFunction[]): Array<{ key: string; title: string; children?: Array<{ key: string; title: string }> }> {
  return rows.map((row) => ({
    key: normalizeKey(row.id),
    title: `${displayName(row)} · ${typeMeta(row.functionType).label}`,
    children: row.children?.length ? buildPermissionNodes(row.children) : undefined
  }))
}

async function fetchRoles() {
  try {
    const res = await listRoleTree()
    roles.value = res.data ?? []
  } catch (e) {
    roles.value = []
    message.error(getErrorMessage(e))
  }
}

async function loadRolePermission() {
  if (selectedRoleId.value === null) return
  permissionLoading.value = true
  try {
    const [fnRes, topRes] = await Promise.all([
      listRoleFunctions(selectedRoleId.value),
      listRoleTopMenus(selectedRoleId.value)
    ])
    checkedFunctionKeys.value = (fnRes.data ?? []).map(String)
    checkedTopMenus.value = (topRes.data ?? []).map(String)
    permissionTreeRef.value?.setCheckedKeys(checkedFunctionKeys.value)
  } catch (e) {
    checkedFunctionKeys.value = []
    checkedTopMenus.value = []
    permissionTreeRef.value?.setCheckedKeys([])
    message.error(getErrorMessage(e))
  } finally {
    permissionLoading.value = false
  }
}

async function refreshPermissionTree() {
  if (selectedRoleId.value !== null && activeTab.value === 'role') await loadRolePermission()
}

function onRoleChange(value: unknown) {
  selectedRoleId.value = value as Id
  loadRolePermission()
}

function onPermissionCheck(keys: Array<string | number>) {
  checkedFunctionKeys.value = keys.map(String)
}

function expandWithAncestors(keys: string[]) {
  const result = new Set(keys)
  for (const key of keys) {
    let parent = parentMap.value[key]
    while (parent && parent !== '-1') {
      result.add(parent)
      parent = parentMap.value[parent]
    }
  }
  return [...result]
}

async function savePermission() {
  if (selectedRoleId.value === null) {
    message.warning('请先选择角色')
    return
  }
  if (isRootRole.value) {
    message.warning('超级管理员角色由系统放行，不需要配置功能权限')
    return
  }
  savingRole.value = true
  try {
    await saveRoleFunctions({
      roleId: selectedRoleId.value,
      functionIds: expandWithAncestors(checkedFunctionKeys.value),
      topMenuIds: checkedTopMenus.value,
      isAutoSaveInterface: true
    })
    message.success('角色权限已保存')
    await loadRolePermission()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    savingRole.value = false
  }
}

onMounted(async () => {
  await fetchMenus()
  await fetchRoles()
})
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <el-tabs v-model="activeTab">
        <el-tab-pane name="function" label="功能菜单">
          <div class="toolbar">
            <span class="xf-help">
              <el-tooltip content="这里维护后端功能资源（菜单、按钮、接口）。当前管理端左侧导航仍是静态菜单，角色授权会控制后端接口与按钮权限，但不会实时改变左侧导航。">
                <el-button type="text" circle aria-label="菜单说明"><QuestionFilled /></el-button>
              </el-tooltip>
            </span>
            <div class="xf-field">
              <span class="xf-field__label">菜单</span>
              <el-input class="xf-w-280"
 v-model="keyword"
 clearable
 placeholder="名称 / 别名 / 编码 / 地址"
                @keyup.enter
              >
                <template #prefix><Search /></template>
              </el-input>
            </div>
            <div class="toolbar__right">
              <el-button v-permission="'SYSTEM_FUNCTION_ADD'" type="primary" @click="openCreate()">
                <Plus />
                新建菜单
              </el-button>
              <el-button v-permission="'SYSTEM_FUNCTION_GENERATE'" @click="confirmGenerate">同步功能点</el-button>
              <el-button @click="fetchMenus">
                <Refresh />
                刷新
              </el-button>
            </div>
          </div>

          <el-table :data="displayTree" v-loading="loading" :expand-row-keys="expandedRowKeys" row-key="id" size="small" @expand-change="onExpand"
              :max-height="isMobile ? 520 : 640">
<el-table-column v-if="isMobile" label="功能名称" show-overflow-tooltip>
        <template #default="{ row }">
        <el-tooltip :content="row.alias || row.functionName">
        <span class="menu-name">{{ row.alias || row.functionName }}</span>
        </el-tooltip>
        </template>
        </el-table-column>
        <el-table-column v-if="isMobile" label="操作" width="90">
        <template #default="{ row }">
        <div class="action-cell">
        <a v-permission="'SYSTEM_FUNCTION_ADD'" @click="openCreate(row)">新增下级</a>
        <a v-permission="'SYSTEM_FUNCTION_UPDATE'" @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click" :placement="isMobile ? 'top-end' : undefined">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-permission="'SYSTEM_FUNCTION_HIDE'" @click="toggleHide(row)">
        {{ row.isHide ? '显示' : '隐藏' }}
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a v-permission="'SYSTEM_FUNCTION_DELETE'" class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-else-if="isNarrowTable" label="功能名称" width="190" show-overflow-tooltip>
        <template #default="{ row }">
        <el-tooltip :content="row.alias || row.functionName">
        <span class="menu-name">{{ row.alias || row.functionName }}</span>
        </el-tooltip>
        </template>
        </el-table-column>
        <el-table-column v-else-if="isNarrowTable" label="类型" width="70">
        <template #default="{ row }">
        <el-tag :type="xfTagType(typeMeta(row.functionType).color)">{{ typeMeta(row.functionType).label }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-else-if="isNarrowTable" prop="url" label="页面 / 接口地址" width="150" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-else-if="isNarrowTable" prop="sort" label="排序" width="56">
        </el-table-column>
        <el-table-column v-else-if="isNarrowTable" label="操作" width="200">
        <template #default="{ row }">
        <div class="action-cell">
        <a v-permission="'SYSTEM_FUNCTION_ADD'" @click="openCreate(row)">新增下级</a>
        <a v-permission="'SYSTEM_FUNCTION_UPDATE'" @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click" :placement="isMobile ? 'top-end' : undefined">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-permission="'SYSTEM_FUNCTION_HIDE'" @click="toggleHide(row)">
        {{ row.isHide ? '显示' : '隐藏' }}
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a v-permission="'SYSTEM_FUNCTION_DELETE'" class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isMobile)" label="功能名称" width="250">
        <template #default="{ row }">
        <el-tooltip :content="row.alias || row.functionName">
        <span class="menu-name">{{ row.alias || row.functionName }}</span>
        </el-tooltip>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isMobile)" prop="code" label="编码" width="200" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isMobile)" label="类型" width="80">
        <template #default="{ row }">
        <el-tag :type="xfTagType(typeMeta(row.functionType).color)">{{ typeMeta(row.functionType).label }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isMobile)" prop="url" label="页面 / 接口地址" width="170" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isMobile)" prop="sort" label="排序" width="60">
        </el-table-column>
        <el-table-column v-if="!(isMobile)" label="显示" width="76">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.isHide ? 'default' : 'green')">{{ row.isHide ? '隐藏' : '显示' }}</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="230">
        <template #default="{ row }">
        <div class="action-cell">
        <a v-permission="'SYSTEM_FUNCTION_ADD'" @click="openCreate(row)">新增下级</a>
        <a v-permission="'SYSTEM_FUNCTION_UPDATE'" @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click" :placement="isMobile ? 'top-end' : undefined">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-permission="'SYSTEM_FUNCTION_HIDE'" @click="toggleHide(row)">
        {{ row.isHide ? '显示' : '隐藏' }}
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a v-permission="'SYSTEM_FUNCTION_DELETE'" class="danger-link" @click="confirmRemove(row)">删除</a>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState
        :description="
 loadError
        ? '功能树取不到，多半是登录态过期或后台服务没起'
        : keyword.trim()
        ? `没有匹配「${keyword.trim()}」的功能节点`
        : '功能树还是空的，先建一级菜单'
        "
        >
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchMenus">重新加载</el-button>
        <el-button v-else-if="keyword.trim()" type="link" @click="keyword = ''">清空搜索</el-button>
        <el-button v-else type="primary" @click="openCreate()">新建一级菜单</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
        </el-tab-pane>

        <el-tab-pane name="role" label="角色授权">
          <div class="role-layout" :class="{ 'is-mobile': isMobile }">
            <div class="role-panel">
              <el-form label-position="top">
                <el-form-item label="授权角色">
                  <el-select
 v-model="selectedRoleId"
 filterable
 placeholder="选择需要配置权限的角色"
                    
                    @change="onRoleChange"
                  >
<el-option v-for="(opt, optIdx) in roleOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
                </el-form-item>
              </el-form>
              <el-alert
 v-if="isRootRole"
 type="warning"
 show-icon
 title="超级管理员由系统直接放行，无需配置权限。"
              />
              <el-alert
 v-else
 type="info"
 show-icon
 title="勾选菜单会一并带上其下接口权限；保存会整体覆盖该角色原有功能权限。"
              />
              <div class="top-menu-block">
                <div class="block-title">顶部菜单可见范围</div>
                <el-checkbox-group v-model="checkedTopMenus"  >
<el-checkbox v-for="(opt, optIdx) in topMenuOptions" :key="optIdx" :value="opt.value">{{ opt.label }}</el-checkbox>
</el-checkbox-group>
              </div>
            </div>

            <div class="permission-panel">
              <div class="block-title">
                功能权限
                <span class="muted">已选 {{ checkedFunctionKeys.length }} 项</span>
              </div>
              <div class="xf-spin-box"  v-loading="permissionLoading">
                <div class="permission-tree">
                  <el-tree
                    v-if="permissionTree.length"
                    ref="permissionTreeRef"
                    checkable
                    default-expand-all
                    node-key="key"
                    :props="{ label: 'title', children: 'children' }"
                    :data="permissionTree"
                    :default-checked-keys="checkedFunctionKeys"
                    @check="(_data: unknown, info: { checkedKeys: Array<string | number> }) => onPermissionCheck(info.checkedKeys)"
                  />
                  <EmptyState v-else description="功能树尚未加载" />
                </div>
              </div>
              <div class="permission-actions">
                <el-button v-permission="'SYSTEM_ROLE_UPDATEFUNCTION'" :disabled="!selectedRoleId || isRootRole" :loading="savingRole" type="primary" @click="savePermission">
                  保存授权
                </el-button>
                <el-button v-permission="'SYSTEM_ROLE_SELECT_URL'" :disabled="!selectedRoleId" @click="loadRolePermission">重新读取</el-button>
              </div>
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <el-drawer
 v-model="formVisible"
      :title="editingId ? '编辑功能节点' : '新建功能节点'"
      :size="isMobile ? '100%' : 640"
 destroy-on-close
    >
      <el-form label-position="top">
        <el-row :gutter="16">
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="功能名称" required>
              <el-input v-model="form.functionName" placeholder="唯一标识或中文名称" :maxlength="80" />
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="别名">
              <el-input v-model="form.alias" placeholder="界面展示名，例如 租户管理" :maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="功能编码" required>
              <el-input v-model="form.code" placeholder="例如 SYSTEM_MENU，全局唯一" :maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="功能类型" required>
              <el-radio-group v-model="form.functionType"  >
<el-radio v-for="(opt, optIdx) in FUNCTION_TYPE_OPTIONS" :key="optIdx" :value="opt.value">{{ opt.label }}</el-radio>
</el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="上级节点">
              <el-select
 v-model="form.parentId"
 clearable
 filterable
 placeholder="不选则为顶级节点"
                
              >
<el-option v-for="(opt, optIdx) in parentOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="排序">
              <el-input-number class="xf-w-full" v-model="form.sort" :min="0" :max="9999" />
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="页面地址 / 接口 URL">
              <el-input v-model="form.url" placeholder="例如 /system/menu 或 /core/function/listTree" :maxlength="180" />
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="前端路由">
              <el-input v-model="form.route" placeholder="可选，例如 system/menu" :maxlength="120" />
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="打开方式">
              <el-select
 v-model="form.target"
                
              >
<el-option v-for="(opt, optIdx) in [
                  { label: '当前窗口', value: '_self' },
                  { label: '新窗口', value: '_blank' }
                ]" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="图标">
              <el-input v-model="form.icon" placeholder="例如 carbon:settings" :maxlength="80" />
            </el-form-item>
          </el-col>
          <el-col :span="isMobile ? 24 : 12">
            <el-form-item label="是否隐藏">
              <el-switch v-model="form.isHide" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input type="textarea" v-model="form.remark" :rows="2" :maxlength="200" show-word-limit />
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
  display: flex;
  flex-wrap: wrap;
  gap: var(--xf-gap);
}

.muted {
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
  margin-left: var(--xf-gap-xs);
}

.menu-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.menu-name.muted {
  margin-left: 0;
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

.role-layout {
  display: flex;
  gap: var(--xf-gap-md);
  min-height: 520px;
}

.role-panel {
  position: relative;
  flex: 0 0 320px;
  padding-right: var(--xf-gap-md);

  /* 1px 分隔线走伪元素，不占内容盒（DESIGN.md §7） */
  &::after {
    content: '';
    position: absolute;
    top: 0;
    right: 0;
    bottom: 0;
    width: 1px;
    background: var(--xf-border);
  }
}

.permission-panel {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.block-title {
  font-weight: 600;
  margin-bottom: var(--xf-gap);
}

.top-menu-block {
  margin-top: var(--xf-gap-lg);
}

.permission-tree {
  background: var(--xf-bg);
  border-radius: var(--xf-radius-sm);
  max-height: 460px;
  min-height: 240px;
  overflow: auto;
  padding: var(--xf-gap);
}

.permission-actions {
  display: flex;
  gap: var(--xf-gap);
  margin-top: var(--xf-gap-md);
}

.role-layout.is-mobile {
  flex-direction: column;
}

.role-layout.is-mobile .role-panel {
  flex: none;
  padding-right: 0;

  /* 竖向堆叠后伪元素分隔线失去左右栏语义，隐藏 */
  &::after {
    display: none;
  }
}
</style>
