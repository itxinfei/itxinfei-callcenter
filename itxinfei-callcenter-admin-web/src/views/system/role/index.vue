<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { Plus, QuestionFilled, Refresh } from '@element-plus/icons-vue'
import { addRole, deleteRoles, listRoleTree, updateRole, type SystemRole } from '@/apis/systemRole'
import {
  addRoleUsers,
  pageUsersByRole,
  removeRoleUsers,
  type SystemUser
} from '@/apis/systemUser'
import {
  listFunctions,
  listMenuClients,
  listRoleFunctions,
  listRoleTopMenus,
  saveRoleFunctions,
  type SystemFunction
} from '@/apis/systemMenu'
import EmptyState from '@/components/EmptyState.vue'
import { useViewport } from '@/composables/useViewport'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'
import type { Id } from '@/apis/types'
import { xfTagType } from '@/consts/status'

const { isMobile } = useViewport()
/** 1200 以下内容区不到 960：主表收掉「租户/备注」，成员表收掉「手机号/组织」 */
const { isMobile: isNarrowTable } = useViewport(1200)

const loading = ref(false)
/** 接口失败不当作"还没有角色" */
const loadError = ref(false)
const tree = ref<SystemRole[]>([])
const expandedRowKeys = ref<Array<string | number>>([])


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

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

function openCreate(parent?: SystemRole) {
  editingId.value = null
  resetForm()
  resetFieldErrors()
  form.parentId = parent?.id
  form.sort = (parent?.children?.length ?? 0) + 1
  formVisible.value = true
}

function openEdit(record: SystemRole) {
  editingId.value = record.id ?? null
  resetForm()
  resetFieldErrors()
  form.name = record.name
  form.alias = record.alias ?? ''
  form.parentId = record.parentId
  form.sort = record.sort ?? 0
  form.remark = record.remark ?? ''
  formVisible.value = true
}

async function submit() {
  resetFieldErrors()
  if (!form.name.trim()) return failField('name', '角色名称不能为空')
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

  pageSizeOptions: ['10', '20', '50'],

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

function onMemberTableChange(current = 1, pageSize = 20){
  memberPage.pageNum = current ?? 1
  memberPage.pageSize = pageSize ?? 10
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
        message.success(`已把「${user.nickName || user.loginId}」移出角色`)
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

  pageSizeOptions: ['10', '20', '50'],

}))

function onCandidateSelectionChange(rows: SystemUser[]) {
  selectedUserIds.value = rows.map((row) => row.id as string | number)
}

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

function onCandidateTableChange(current = 1, pageSize = 20){
  candidatePage.pageNum = current ?? 1
  candidatePage.pageSize = pageSize ?? 10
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
    message.success(`已把 ${selectedUserIds.value.length} 位成员加入角色`)
    addOpen.value = false
    fetchMembers()
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    addLoading.value = false
  }
}

/* ------------------------------------------------------------------
 * 功能权限：角色页原本只到「建 / 改 / 拉人」，给角色挂菜单与按钮的口
 * 只在「菜单权限」页的第二个 tab 里，从角色这边看等于没做完。
 ------------------------------------------------------------------ */
interface PermNode {
  key: string
  title: string
  type?: string
  children?: PermNode[]
}

const permOpen = ref(false)
const permRole = ref<SystemRole | null>(null)
const permLoading = ref(false)
const permSaving = ref(false)
const permLoadError = ref(false)
const permTree = ref<PermNode[]>([])
const permChecked = ref<string[]>([])
const permExpanded = ref<string[]>([])
const permClientId = ref<Id | null>(null)
const permTotal = ref(0)
const permParentMap = ref<Record<string, string>>({})
/** 树里全部节点 key：用来识别"已授权但不在这棵树里"的功能（其他端的菜单） */
const permAllKeys = computed(() => {
  const keys = new Set<string>()
  const walk = (nodes: PermNode[]) => {
    for (const node of nodes) {
      keys.add(node.key)
      if (node.children?.length) walk(node.children)
    }
  }
  walk(permTree.value)
  return keys
})
/** 不在当前树里的授权（不清掉，保存时原样带上），否则一次保存就把别的端权限洗没了 */
const permHidden = ref<string[]>([])
/** 顶部菜单（左侧导航一级）与功能树是两套 id：混用会撞外键，分开存 */
const permTopMenuOptions = ref<Array<{ label: string; value: string }>>([])
const permTopMenuIds = ref<string[]>([])
const permIsRootRole = computed(() => permRole.value?.alias === 'root')
const permKeyword = ref('')
/** 非受控树：改初始展开集合要重挂节点，用 key 控制 */
const permRenderKey = ref(0)
const permInitialExpanded = ref<string[]>([])

const permDisplayTree = computed(() => {
  const keyword = permKeyword.value.trim().toLowerCase()
  if (!keyword) return permTree.value
  const filter = (nodes: PermNode[]): PermNode[] => {
    const result: PermNode[] = []
    for (const node of nodes) {
      const children = node.children ? filter(node.children) : []
      if (node.title.toLowerCase().includes(keyword) || children.length) {
        result.push({ ...node, children: children.length ? children : undefined })
      }
    }
    return result
  }
  return filter(permTree.value)
})

function permMatchAncestors(nodes: PermNode[], keyword: string): string[] {
  const result: string[] = []
  for (const node of nodes) {
    const childKeys = node.children?.length ? permMatchAncestors(node.children, keyword) : []
    const selfHit = node.title.toLowerCase().includes(keyword)
    if (selfHit || childKeys.length) result.push(node.key, ...childKeys)
  }
  return result
}

function onPermSearch() {
  const keyword = permKeyword.value.trim().toLowerCase()
  permInitialExpanded.value = keyword
    ? permMatchAncestors(permTree.value, keyword)
    : expandPermAncestors(permChecked.value)
  permRenderKey.value += 1
}

// 清空搜索框时把树恢复成全量
watch(permKeyword, (value) => {
  if (!value && permTree.value.length) onPermSearch()
})

function permTypeLabel(type?: number) {
  if (type === 0) return '按钮'
  if (type === 2) return '接口'
  return '菜单'
}

function toPermNodes(rows: SystemFunction[]): PermNode[] {
  return rows
    .filter((row) => row.id !== undefined)
    .map((row) => {
      const key = String(row.id)
      permTotal.value += 1
      return {
        key,
        // functionName 多为 i18n key（menu.tenant 这类），能读到别名时优先给中文
        title: `${row.alias?.trim() || row.functionName || row.code} · ${permTypeLabel(row.functionType)}`,
        children: row.children?.length ? toPermNodes(row.children) : undefined
      }
    })
}

function collectPermParents(nodes: PermNode[], parentKey?: string) {
  for (const node of nodes) {
    if (parentKey) permParentMap.value[node.key] = parentKey
    if (node.children?.length) collectPermParents(node.children, node.key)
  }
}

async function loadPermChildren(rows: SystemFunction[]): Promise<SystemFunction[]> {
  // 一级菜单下挂着不少子树，串行拉会让人盯着空抽屉等十几秒；这里按层并发
  return Promise.all(
    rows.map(async (row) => {
      if (!row.hasChildren || row.id === undefined || permClientId.value === null) {
        return { ...row, children: undefined }
      }
      try {
        const res = await listFunctions(permClientId.value, row.id)
        const children = await loadPermChildren(res.data ?? [])
        return { ...row, children: children.length ? children : undefined }
      } catch {
        // 某一层取不到就按叶子处理，不整棵树失败
        return { ...row, children: undefined }
      }
    })
  )
}

async function loadPermTree() {
  permLoadError.value = false
  permTree.value = []
  permTotal.value = 0
  permParentMap.value = {}
  try {
    if (permClientId.value === null) {
      const clients = await listMenuClients()
      permClientId.value = clients.data?.[0]?.id ?? null
      permTopMenuOptions.value = (clients.data ?? []).flatMap((client) =>
        (client.children ?? []).map((menu) => ({ label: menu.name, value: String(menu.id) }))
      )
    }
    if (permClientId.value === null) {
      permLoadError.value = true
      return
    }
    const roots = await listFunctions(permClientId.value)
    const expanded = await loadPermChildren(roots.data ?? [])
    permTree.value = toPermNodes(expanded)
    collectPermParents(permTree.value)
  } catch (e) {
    permLoadError.value = true
    message.error(getErrorMessage(e))
  }
}

function expandPermAncestors(keys: string[]) {
  const all = new Set(keys)
  for (const key of keys) {
    let parent = permParentMap.value[key]
    while (parent) {
      all.add(parent)
      parent = permParentMap.value[parent]
    }
  }
  return [...all]
}

async function openPermission(record: SystemRole) {
  permRole.value = record
  permOpen.value = true
  permChecked.value = []
  permExpanded.value = []
  permHidden.value = []
  permKeyword.value = ''
  permInitialExpanded.value = []
  // 菜单资源可能第一次才拉，整段都算加载中，否则抽屉先闪一下"没有可分配的菜单"
  permLoading.value = true
  try {
    if (!permTree.value.length) await loadPermTree()
    if (record.id === undefined) return
    const [fnRes, topRes] = await Promise.all([listRoleFunctions(record.id), listRoleTopMenus(record.id)])
    const granted = (fnRes.data ?? []).map(String)
    permHidden.value = granted.filter((key) => !permAllKeys.value.has(key))
    permChecked.value = granted
    const tops = (topRes.data ?? []).map(String)
    permTopMenuIds.value = tops
    // 顶层菜单一定要在展开集合里，否则用户看不到自己已授权的菜单树
    permExpanded.value = expandPermAncestors([...permChecked.value, ...tops])
    permInitialExpanded.value = permExpanded.value
    permRenderKey.value += 1
  } catch (e) {
    permLoadError.value = true
    message.error(getErrorMessage(e))
  } finally {
    permLoading.value = false
  }
}

function onPermCheck(checked: unknown) {
  const keys = Array.isArray(checked) ? checked : (checked as { checked?: unknown[] })?.checked
  const treeKeys = ((keys ?? []) as Array<string | number>).map(String)
  // 勾选只回传树内节点，其他端的授权要自己补回去
  permChecked.value = [...permHidden.value, ...treeKeys]
}

function checkAllPerm() {
  const keys: string[] = [...permHidden.value]
  const walk = (nodes: PermNode[]) => {
    for (const node of nodes) {
      keys.push(node.key)
      if (node.children?.length) walk(node.children)
    }
  }
  walk(permTree.value)
  permChecked.value = keys
}

/** 清空只清这棵树上的勾选，其他端的授权保留 */
function clearPermChecked() {
  permChecked.value = [...permHidden.value]
}

async function submitPermission() {
  if (!permRole.value?.id) return
  if (permIsRootRole.value) {
    message.warning('超级管理员角色由系统放行，不需要配置功能权限')
    return
  }
  permSaving.value = true
  try {
    await saveRoleFunctions({
      roleId: permRole.value.id,
      functionIds: expandPermAncestors(permChecked.value),
      topMenuIds: permTopMenuIds.value,
      isAutoSaveInterface: true
    })
    message.success('角色权限已保存')
    permOpen.value = false
  } catch (e) {
    message.error(getErrorMessage(e))
  } finally {
    permSaving.value = false
  }
}

onMounted(fetchTree)
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid">
      <div class="toolbar">
        <span class="xf-help">
          <el-tooltip content="角色决定用户可见菜单与操作按钮。超级管理员、匿名用户为系统内置角色，只能查看不能删除。">
            <el-button type="text" circle aria-label="角色说明"><QuestionFilled /></el-button>
          </el-tooltip>
        </span>
        <div class="toolbar__right">
          <el-button v-permission="'SYSTEM_ROLE_ADD'" type="primary" @click="openCreate()">
            <Plus />
            {{ isMobile ? '新建' : '新建角色' }}
          </el-button>
          <el-button @click="fetchTree" :aria-label="isMobile ? '刷新' : undefined">
            <Refresh />
            <template v-if="!isMobile">刷新</template>
          </el-button>
        </div>
      </div>

      <el-table :data="tree" v-loading="loading" :expand-row-keys="expandedRowKeys" row-key="id" size="small" @expand-change="onExpand">
<el-table-column v-if="isMobile" prop="name" label="角色名称" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isMobile" label="操作" width="96">
        <template #default="{ row }">
        <div v-if="!isMobile" class="action-cell">
        <a v-permission="'SYSTEM_ROLE_ADD'" @click="openCreate(row)">新增下级</a>
        <a v-permission="'SYSTEM_ROLE_UPDATE'" @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-permission="'SYSTEM_ROLE_UPDATE'" @click="openPermission(row)">功能权限</el-dropdown-item>
        <el-dropdown-item v-permission="'SYSTEM_ROLE_USER'" @click="openMembers(row)">成员</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a
 v-permission="'SYSTEM_ROLE_DELETE'"
 class="danger-link"
        :class="{ disabled: row.isSysRole === true || row.isSysRole === 1 }"
        @click="confirmRemove(row)"
        >
        删除
        </a>
        </div>
        <div v-else class="action-cell">
        <a v-permission="'SYSTEM_ROLE_UPDATE'" @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-permission="'SYSTEM_ROLE_ADD'" @click="openCreate(row)">新增下级</el-dropdown-item>
        <el-dropdown-item v-permission="'SYSTEM_ROLE_UPDATE'" @click="openPermission(row)">功能权限</el-dropdown-item>
        <el-dropdown-item v-permission="'SYSTEM_ROLE_USER'" @click="openMembers(row)">成员</el-dropdown-item>
        <el-dropdown-item
 v-permission="'SYSTEM_ROLE_DELETE'"
        :disabled="row.isSysRole === true || row.isSysRole === 1"
        @click="confirmRemove(row)"
        >
        <span class="danger-link">删除</span>
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-else-if="isNarrowTable" prop="name" label="角色名称" width="130" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-else-if="isNarrowTable" prop="alias" label="别名" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-else-if="isNarrowTable" label="类型" width="80">
        <template #default="{ row }">
        <el-tag v-if="row.isSysRole === true || row.isSysRole === 1" :type="xfTagType('orange')">系统内置</el-tag>
        <el-tag v-else :type="xfTagType('blue')">业务角色</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-else-if="isNarrowTable" prop="sort" label="排序" width="60" align="right">
        </el-table-column>
        <el-table-column v-else-if="isNarrowTable" label="操作" width="200">
        <template #default="{ row }">
        <div v-if="!isMobile" class="action-cell">
        <a v-permission="'SYSTEM_ROLE_ADD'" @click="openCreate(row)">新增下级</a>
        <a v-permission="'SYSTEM_ROLE_UPDATE'" @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-permission="'SYSTEM_ROLE_UPDATE'" @click="openPermission(row)">功能权限</el-dropdown-item>
        <el-dropdown-item v-permission="'SYSTEM_ROLE_USER'" @click="openMembers(row)">成员</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a
 v-permission="'SYSTEM_ROLE_DELETE'"
 class="danger-link"
        :class="{ disabled: row.isSysRole === true || row.isSysRole === 1 }"
        @click="confirmRemove(row)"
        >
        删除
        </a>
        </div>
        <div v-else class="action-cell">
        <a v-permission="'SYSTEM_ROLE_UPDATE'" @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-permission="'SYSTEM_ROLE_ADD'" @click="openCreate(row)">新增下级</el-dropdown-item>
        <el-dropdown-item v-permission="'SYSTEM_ROLE_UPDATE'" @click="openPermission(row)">功能权限</el-dropdown-item>
        <el-dropdown-item v-permission="'SYSTEM_ROLE_USER'" @click="openMembers(row)">成员</el-dropdown-item>
        <el-dropdown-item
 v-permission="'SYSTEM_ROLE_DELETE'"
        :disabled="row.isSysRole === true || row.isSysRole === 1"
        @click="confirmRemove(row)"
        >
        <span class="danger-link">删除</span>
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        </div>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isMobile)" prop="name" label="角色名称">
        </el-table-column>
        <el-table-column v-if="!(isMobile)" prop="alias" label="别名" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isMobile)" prop="tenantName" label="租户" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!(isMobile)" label="类型">
        <template #default="{ row }">
        <el-tag v-if="row.isSysRole === true || row.isSysRole === 1" :type="xfTagType('orange')">系统内置</el-tag>
        <el-tag v-else :type="xfTagType('blue')">业务角色</el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!(isMobile)" prop="sort" label="排序" align="right">
        </el-table-column>
        <el-table-column v-if="!(isMobile)" prop="remark" label="备注" show-overflow-tooltip>
        <template #default="{ row }">
        {{ row.remark || '—' }}
        </template>
        </el-table-column>
        <el-table-column v-else label="操作" width="240">
        <template #default="{ row }">
        <div v-if="!isMobile" class="action-cell">
        <a v-permission="'SYSTEM_ROLE_ADD'" @click="openCreate(row)">新增下级</a>
        <a v-permission="'SYSTEM_ROLE_UPDATE'" @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-permission="'SYSTEM_ROLE_UPDATE'" @click="openPermission(row)">功能权限</el-dropdown-item>
        <el-dropdown-item v-permission="'SYSTEM_ROLE_USER'" @click="openMembers(row)">成员</el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        <a
 v-permission="'SYSTEM_ROLE_DELETE'"
 class="danger-link"
        :class="{ disabled: row.isSysRole === true || row.isSysRole === 1 }"
        @click="confirmRemove(row)"
        >
        删除
        </a>
        </div>
        <div v-else class="action-cell">
        <a v-permission="'SYSTEM_ROLE_UPDATE'" @click="openEdit(row)">编辑</a>
        <el-dropdown trigger="click">
        <a @click.prevent>更多</a>
        <template #dropdown>
        <el-dropdown-menu>
        <el-dropdown-item v-permission="'SYSTEM_ROLE_ADD'" @click="openCreate(row)">新增下级</el-dropdown-item>
        <el-dropdown-item v-permission="'SYSTEM_ROLE_UPDATE'" @click="openPermission(row)">功能权限</el-dropdown-item>
        <el-dropdown-item v-permission="'SYSTEM_ROLE_USER'" @click="openMembers(row)">成员</el-dropdown-item>
        <el-dropdown-item
 v-permission="'SYSTEM_ROLE_DELETE'"
        :disabled="row.isSysRole === true || row.isSysRole === 1"
        @click="confirmRemove(row)"
        >
        <span class="danger-link">删除</span>
        </el-dropdown-item>
        </el-dropdown-menu>
        </template>
        </el-dropdown>
        </div>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState
        :description="
 loadError ? '角色树暂时取不到，稍后重试' : '还没有角色，权限按角色分配'
        "
        >
        <template #action>
        <el-button v-if="loadError" type="link" @click="fetchTree">重新加载</el-button>
        <el-button v-else type="primary" @click="openCreate()">新建角色</el-button>
        </template>
        </EmptyState>
        </template>
      </el-table>
    </div>

    <el-dialog
 v-model="formVisible"
      :title="editingId ? '编辑角色' : '新建角色'"
 width="640px"
      
      
    >
      <el-form label-position="top">
        <el-form-item
 label="角色名称"
 required
          
          :error="fieldHelp('name')"
        >
          <el-input v-model="form.name" placeholder="例如：坐席组长" :maxlength="50" />
        </el-form-item>
        <el-form-item label="角色别名">
          <el-input v-model="form.alias" placeholder="英文标识，用于代码鉴权，例如 team_leader" :maxlength="50" />
        </el-form-item>
        <el-form-item label="上级角色">
          <el-select
 v-model="form.parentId"
 clearable
 filterable
 placeholder="不选则为顶级角色"
            
          >
<el-option v-for="(opt, optIdx) in parentOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number class="xf-w-160" v-model="form.sort" :min="0" :max="9999" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input type="textarea" v-model="form.remark" :rows="3" :maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
    </el-dialog>

    <el-drawer
 v-model="membersOpen"
         
     :size="isMobile ? '100%' : 720"
      :title="`角色成员 · ${memberRole?.name ?? ''}`"
 destroy-on-close
    >
      <div class="toolbar member-toolbar">
        <el-input
 v-model="memberKeyword"
 clearable
 placeholder="按登录账号搜索"
 class="xf-max-w-260"
          @keyup.enter="searchMembers"
        />
        <el-button v-permission="'SYSTEM_ROLE_ADDUSER'" type="primary" @click="openAddMembers">添加成员</el-button>
      </div>
      <el-table :data="members" v-loading="memberLoading" row-key="id" size="small">
<el-table-column v-if="isNarrowTable" prop="loginId" label="登录账号" width="110" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="nickName" label="昵称" width="90" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="telephone" label="手机号" width="110" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="orgName" label="组织" width="110" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="状态" width="70">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.activationStatus === false ? 'default' : 'green')">
        {{ row.activationStatus === false ? '停用' : '正常' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="操作" width="90">
        <template #default="{ row }">
        <a v-permission="'SYSTEM_ROLE_DELUSER'" class="danger-link" @click="confirmRemoveMember(row)">移出</a>
        </template>
        </el-table-column>
        <el-table-column v-if="!isNarrowTable" prop="loginId" label="登录账号" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!isNarrowTable" prop="nickName" label="昵称" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!isNarrowTable" prop="telephone" label="手机号" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!isNarrowTable" prop="orgName" label="组织" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!isNarrowTable" label="状态">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.activationStatus === false ? 'default' : 'green')">
        {{ row.activationStatus === false ? '停用' : '正常' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!isNarrowTable" prop="createTime" label="创建时间">
        </el-table-column>
        <el-table-column v-if="!isNarrowTable" label="操作" width="90">
        <template #default="{ row }">
        <a v-permission="'SYSTEM_ROLE_DELUSER'" class="danger-link" @click="confirmRemoveMember(row)">移出</a>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState description="该角色还没有成员" />
        </template>
      </el-table>
      <el-pagination
        :current-page="memberPagination.current"
        :page-size="memberPagination.pageSize"
        :total="memberPagination.total"
        :page-sizes="[10, 20, 50]"
 layout="total, sizes, prev, pager, next"
        @change="onMemberTableChange"
      />
    <template #footer>
          <el-button @click="formVisible = false">取消</el-button>
          <el-button type="primary" :loading="formLoading" @click="submit">保存</el-button>
        </template>
</el-drawer>

    <el-drawer
 v-model="addOpen"
      :title="`添加成员 · ${memberRole?.name ?? ''}`"
      :size="isMobile ? '100%' : 640"
 destroy-on-close
    >
      <el-alert
 type="info"
 show-icon
 :title="`已选择 ${selectedUserIds.length} 位用户；只提交当前勾选，跨页后需重新选择。`"
 class="xf-mb-sm"
      />
      <div class="toolbar member-toolbar">
        <el-input
 v-model="candidateKeyword"
 clearable
 placeholder="按登录账号搜索"
 class="xf-max-w-260"
          @keyup.enter="searchCandidates"
        />
      </div>
      <el-table :data="candidates" v-loading="candidateLoading" row-key="id" size="small" @selection-change="onCandidateSelectionChange">
        <el-table-column type="selection" width="48" />
        <el-table-column v-if="isNarrowTable" prop="loginId" label="登录账号" width="110" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="nickName" label="昵称" width="90" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="telephone" label="手机号" width="110" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" prop="orgName" label="组织" width="110" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="isNarrowTable" label="状态" width="70">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.activationStatus === false ? 'default' : 'green')">
        {{ row.activationStatus === false ? '停用' : '正常' }}
        </el-tag>
        </template>
        </el-table-column>
        <el-table-column v-if="!isNarrowTable" prop="loginId" label="登录账号" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!isNarrowTable" prop="nickName" label="昵称" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!isNarrowTable" prop="telephone" label="手机号" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!isNarrowTable" prop="orgName" label="组织" show-overflow-tooltip>
        </el-table-column>
        <el-table-column v-if="!isNarrowTable" label="状态">
        <template #default="{ row }">
        <el-tag :type="xfTagType(row.activationStatus === false ? 'default' : 'green')">
        {{ row.activationStatus === false ? '停用' : '正常' }}
        </el-tag>
        </template>
        </el-table-column>
        <template #empty>
        <EmptyState description="没有可添加的用户" />
        </template>
      </el-table>
      <el-pagination
        :current-page="candidatePagination.current"
        :page-size="candidatePagination.pageSize"
        :total="candidatePagination.total"
        :page-sizes="[10, 20, 50]"
 layout="total, sizes, prev, pager, next"
        @change="onCandidateTableChange"
      />
      <template #footer>
        <div class="xf-drawer-footer">
          <el-button @click="addOpen = false">取消</el-button>
          <el-button type="primary" :loading="addLoading" @click="submitAddMembers">添加</el-button>
        </div>
      </template>
    </el-drawer>

    <el-drawer
 v-model="permOpen"
      :size="isMobile ? '100%' : 720"
      :title="`功能权限 · ${permRole?.name ?? ''}`"
 destroy-on-close
    >
      <el-alert
 v-if="permIsRootRole"
 type="warning"
 show-icon
 title="超级管理员由系统放行，不需要也不建议配置功能权限"
 class="xf-mb-sm"
      />
      <el-alert
 v-else
 type="info"
 show-icon
 title="勾选这个角色能用的菜单、按钮和接口；保存时会自动带上所选节点下属的接口权限"
 class="xf-mb-sm"
      />
      <el-alert
 v-if="!permIsRootRole && permHidden.length"
 type="warning"
 show-icon
 :title="`本角色另有 ${permHidden.length} 项授权不在当前菜单树里（来自其他端菜单），保存时原样保留`"
 class="xf-mb-sm"
      />
      <div class="perm-field">
        <span class="xf-field__label">顶部菜单</span>
        <el-select
 v-model="permTopMenuIds"
 class="xf-grow-1"
 multiple
 clearable
 placeholder="决定左侧导航显示哪些一级菜单，不选则一级导航为空"
          
          :disabled="permIsRootRole"
        >
<el-option v-for="(opt, optIdx) in permTopMenuOptions" :key="optIdx" :label="opt.label" :value="opt.value" />
</el-select>
      </div>
      <div class="toolbar perm-toolbar">
        <el-input
 v-model="permKeyword"
 clearable
 placeholder="搜索菜单 / 按钮名称"
 class="xf-max-w-260"
          @keyup.enter="onPermSearch"
        />
        <div class="toolbar__right">
          <span class="perm-count">已选 {{ permChecked.length }} 项，共 {{ permTotal }} 项</span>
          <el-button size="small" :disabled="permIsRootRole" @click="checkAllPerm">全选</el-button>
          <el-button size="small" :disabled="permIsRootRole" @click="clearPermChecked">清空</el-button>
        </div>
      </div>
      <div class="xf-spin-box"  v-loading="permLoading">
        <div v-if="permLoadError" class="perm-empty">
          <EmptyState description="菜单资源没取到，先确认后端菜单接口可用">
            <template #action>
              <el-button type="link" @click="loadPermTree">重新加载</el-button>
            </template>
          </EmptyState>
        </div>
        <div v-else-if="!permTree.length" class="perm-empty">
          <EmptyState description="还没有可分配的菜单资源，先在「菜单权限」里同步功能点" />
        </div>
        <div v-else-if="!permDisplayTree.length" class="perm-empty">
          <EmptyState description="没有匹配的菜单或按钮，换个关键词再试" />
        </div>
        <el-tree
          v-else
          :key="permRenderKey"
          node-key="key"
          :props="{ label: 'title', children: 'children' }"
          :data="permDisplayTree"
          :default-checked-keys="permChecked"
          :default-expanded-keys="permInitialExpanded"
          :disabled="permIsRootRole"
          checkable
          @check="(_data: unknown, info: { checkedKeys: Array<string | number> }) => onPermCheck(info.checkedKeys)"
        />
      </div>
      <template #footer>
        <div class="xf-drawer-footer">
          <el-button @click="permOpen = false">关闭</el-button>
          <el-button type="primary" :loading="permSaving" :disabled="permIsRootRole" @click="submitPermission">
            保存
          </el-button>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<style scoped lang="less">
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

.action-cell {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);

  .danger-link {
    margin-left: auto;
  }
}

.perm-toolbar {
  align-items: center;
  margin-bottom: var(--xf-gap);
}

.perm-count {
  color: var(--xf-text-2);
  font-size: var(--xf-font-sm);
}

.perm-field {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap);
}

.perm-empty {
  padding: var(--xf-gap-lg) 0;
}
</style>
