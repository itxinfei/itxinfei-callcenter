import { computed, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { listRoleTree, type SystemRole } from '@/apis/systemRole'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'

/** 角色树：取数、展开态，以及给弹层用的上级角色选项 */
export function useRoleTree() {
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

  function onExpand(expanded: boolean, record: SystemRole) {
    if (record.id === undefined) return
    expandedRowKeys.value = expanded
      ? [...expandedRowKeys.value, record.id as string | number]
      : expandedRowKeys.value.filter((key) => key !== record.id)
  }

  return { loading, loadError, tree, expandedRowKeys, parentOptions, fetchTree, onExpand }
}
