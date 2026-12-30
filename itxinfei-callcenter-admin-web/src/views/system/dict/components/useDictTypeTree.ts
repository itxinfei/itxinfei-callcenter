import { computed, ref, type ComputedRef, type Ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { listDictTypeTree, type DictTypeNode } from '@/apis/systemDict'
import { getErrorMessage } from '@/utils/error'
import type { FlatType } from './dictTypes'

interface UseDictTypeTreeOptions {
  /** 当前选中的类型编码，由页面持有（列表取数也要用） */
  currentCode: Ref<string>
  /** 重新拉取当前类型的字典项 */
  reloadItems: () => void | Promise<void>
  /** 换类型：清关键词回第一页 */
  resetItemQuery: () => void
  /** 类型被清空时同步清掉列表 */
  clearItems: () => void
}

/**
 * 左侧字典类型树：状态、摊平、关键词过滤、拉取与选中。
 * 选中/重载类型后通过回调驱动右侧字典项列表，保持两级联动口径不变。
 */
export function useDictTypeTree(options: UseDictTypeTreeOptions) {
  const typeTree = ref<DictTypeNode[]>([])
  const typeLoading = ref(false)
  const typeLoadError = ref(false)
  const typeKeyword = ref('')

  const flatTypes = computed<FlatType[]>(() => {
    const list: FlatType[] = []
    function walk(nodes: DictTypeNode[], depth: number) {
      for (const node of nodes) {
        list.push({ node, depth })
        if (node.children?.length) walk(node.children, depth + 1)
      }
    }
    walk(typeTree.value, 0)
    return list
  })

  const visibleTypes = computed<FlatType[]>(() => {
    const keyword = typeKeyword.value.trim().toLowerCase()
    if (!keyword) return flatTypes.value
    return flatTypes.value.filter(({ node }) => {
      return (node.dictTypeName ?? '').toLowerCase().includes(keyword)
        || (node.dictTypeCode ?? '').toLowerCase().includes(keyword)
    })
  })

  const currentType: ComputedRef<DictTypeNode | null> = computed(() => {
    return flatTypes.value.find(({ node }) => node.dictTypeCode === options.currentCode.value)?.node ?? null
  })

  function depthClass(depth: number) {
    return depth > 0 ? `dict-type--d${Math.min(depth, 3)}` : ''
  }

  async function fetch(keepCurrent = true) {
    typeLoading.value = true
    try {
      const res = await listDictTypeTree()
      typeTree.value = res.data ?? []
      typeLoadError.value = false
      const available = flatTypes.value
      if (!available.length) {
        options.currentCode.value = ''
        options.clearItems()
        return
      }
      const stillExists = available.some(({ node }) => node.dictTypeCode === options.currentCode.value)
      if (!keepCurrent || !stillExists) {
        const preferred = available.find(({ node }) => node.dictTypeCode === 'MODEL_PROTOCOL')
        options.currentCode.value = (preferred ?? available[0]).node.dictTypeCode
        options.resetItemQuery()
      }
      await options.reloadItems()
    } catch (e) {
      typeTree.value = []
      typeLoadError.value = true
      message.error(getErrorMessage(e))
    } finally {
      typeLoading.value = false
    }
  }

  function select(node: DictTypeNode) {
    if (node.dictTypeCode === options.currentCode.value) return
    options.currentCode.value = node.dictTypeCode
    options.resetItemQuery()
    options.reloadItems()
  }

  function reloadAll() {
    fetch(true)
  }

  return {
    typeTree,
    typeLoading,
    typeLoadError,
    typeKeyword,
    flatTypes,
    visibleTypes,
    currentType,
    depthClass,
    fetch,
    select,
    reloadAll,
  }
}
