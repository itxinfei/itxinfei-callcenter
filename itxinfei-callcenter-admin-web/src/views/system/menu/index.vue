<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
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
import FunctionFormDrawer from './components/FunctionFormDrawer.vue'
import FunctionMenuPane from './components/FunctionMenuPane.vue'
import RolePermissionPane from './components/RolePermissionPane.vue'
import { useViewport } from '@/composables/useViewport'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'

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
const rolePaneRef = ref<InstanceType<typeof RolePermissionPane> | null>(null)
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
    rolePaneRef.value?.setCheckedKeys(checkedFunctionKeys.value)
  } catch (e) {
    checkedFunctionKeys.value = []
    checkedTopMenus.value = []
    rolePaneRef.value?.setCheckedKeys([])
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
        <FunctionMenuPane
          :display-tree="displayTree"
          :loading="loading"
          :expanded-row-keys="expandedRowKeys"
          v-model:keyword="keyword"
          :is-mobile="isMobile"
          :is-narrow-table="isNarrowTable"
          :load-error="loadError"
          :on-expand="onExpand"
          :open-create="openCreate"
          :open-edit="openEdit"
          :toggle-hide="toggleHide"
          :confirm-remove="confirmRemove"
          :fetch-menus="fetchMenus"
          :confirm-generate="confirmGenerate"
        />

        <RolePermissionPane
          ref="rolePaneRef"
          v-model:selected-role-id="selectedRoleId"
          v-model:checked-top-menus="checkedTopMenus"
          :is-mobile="isMobile"
          :is-root-role="isRootRole"
          :role-options="roleOptions"
          :checked-function-keys="checkedFunctionKeys"
          :top-menu-options="topMenuOptions"
          :permission-tree="permissionTree"
          :permission-loading="permissionLoading"
          :saving-role="savingRole"
          :on-role-change="onRoleChange"
          :on-permission-check="onPermissionCheck"
          :save-permission="savePermission"
          :load-role-permission="loadRolePermission"
        />
      </el-tabs>
    </div>

    <FunctionFormDrawer
      v-model:open="formVisible"
      :editing-id="editingId"
      :is-mobile="isMobile"
      :form="form"
      :parent-options="parentOptions"
      :form-loading="formLoading"
      :submit="submit"
    />
  </div>
</template>
