import { computed, ref, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  listFunctions,
  listMenuClients,
  listRoleFunctions,
  listRoleTopMenus,
  saveRoleFunctions,
  type SystemFunction
} from '@/apis/systemMenu'
import type { SystemRole } from '@/apis/systemRole'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'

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

/** 功能权限抽屉的全部状态与动作：树构建、勾选、搜索、保存 */
export function useRolePermission() {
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

  return {
    permOpen,
    permRole,
    permIsRootRole,
    permLoading,
    permSaving,
    permLoadError,
    permTree,
    permChecked,
    permTopMenuOptions,
    permTopMenuIds,
    permKeyword,
    permTotal,
    permHidden,
    permDisplayTree,
    permInitialExpanded,
    permRenderKey,
    openPermission,
    onPermSearch,
    checkAllPerm,
    clearPermChecked,
    loadPermTree,
    onPermCheck,
    submitPermission
  }
}
