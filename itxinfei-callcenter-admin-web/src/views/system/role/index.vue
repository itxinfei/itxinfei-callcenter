<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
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
import { useViewport } from '@/composables/useViewport'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'
import type { Id } from '@/apis/types'
import RoleToolbar from './components/RoleToolbar.vue'
import RoleTableCard from './components/RoleTableCard.vue'
import RoleFormDialog from './components/RoleFormDialog.vue'
import RoleMembersDrawer from './components/RoleMembersDrawer.vue'
import RoleAddMemberDrawer from './components/RoleAddMemberDrawer.vue'
import RolePermissionDrawer from './components/RolePermissionDrawer.vue'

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
      <RoleToolbar :is-mobile="isMobile" :open-create="openCreate" :fetch-tree="fetchTree" />
      <RoleTableCard
        :loading="loading"
        :tree="tree"
        :expanded-row-keys="expandedRowKeys"
        :load-error="loadError"
        :is-mobile="isMobile"
        :is-narrow-table="isNarrowTable"
        :on-expand="onExpand"
        :fetch-tree="fetchTree"
        :open-create="openCreate"
        :open-edit="openEdit"
        :open-permission="openPermission"
        :open-members="openMembers"
        :confirm-remove="confirmRemove"
      />
    </div>

    <RoleFormDialog
      :open="formVisible"
      :editing-id="editingId"
      :form-loading="formLoading"
      :form="form"
      :parent-options="parentOptions"
      :field-help="fieldHelp"
      :submit="submit"
      @update:open="formVisible = $event"
    />

    <RoleMembersDrawer
      :open="membersOpen"
      :is-mobile="isMobile"
      :is-narrow-table="isNarrowTable"
      :member-role="memberRole"
      v-model:member-keyword="memberKeyword"
      :member-loading="memberLoading"
      :members="members"
      :member-pagination="memberPagination"
      v-model:form-visible="formVisible"
      :form-loading="formLoading"
      :search-members="searchMembers"
      :open-add-members="openAddMembers"
      :confirm-remove-member="confirmRemoveMember"
      :on-member-table-change="onMemberTableChange"
      :submit="submit"
      @update:open="membersOpen = $event"
    />

    <RoleAddMemberDrawer
      :open="addOpen"
      :is-mobile="isMobile"
      :is-narrow-table="isNarrowTable"
      :member-role="memberRole"
      :selected-user-ids="selectedUserIds"
      v-model:candidate-keyword="candidateKeyword"
      :candidate-loading="candidateLoading"
      :candidates="candidates"
      :candidate-pagination="candidatePagination"
      :add-loading="addLoading"
      :search-candidates="searchCandidates"
      :on-candidate-selection-change="onCandidateSelectionChange"
      :on-candidate-table-change="onCandidateTableChange"
      :submit-add-members="submitAddMembers"
      @update:open="addOpen = $event"
    />

    <RolePermissionDrawer
      :open="permOpen"
      :is-mobile="isMobile"
      :perm-role="permRole"
      :perm-is-root-role="permIsRootRole"
      :perm-hidden="permHidden"
      v-model:perm-top-menu-ids="permTopMenuIds"
      :perm-top-menu-options="permTopMenuOptions"
      v-model:perm-keyword="permKeyword"
      :perm-checked="permChecked"
      :perm-total="permTotal"
      :perm-tree="permTree"
      :perm-display-tree="permDisplayTree"
      :perm-initial-expanded="permInitialExpanded"
      :perm-render-key="permRenderKey"
      :perm-loading="permLoading"
      :perm-load-error="permLoadError"
      :perm-saving="permSaving"
      :on-perm-search="onPermSearch"
      :check-all-perm="checkAllPerm"
      :clear-perm-checked="clearPermChecked"
      :load-perm-tree="loadPermTree"
      :on-perm-check="onPermCheck"
      :submit-permission="submitPermission"
      @update:open="permOpen = $event"
    />
  </div>
</template>
