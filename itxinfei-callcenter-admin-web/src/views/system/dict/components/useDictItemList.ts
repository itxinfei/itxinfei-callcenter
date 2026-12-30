import { computed, reactive, ref, type Ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { pageDictItems, type DictItem, type DictQuery } from '@/apis/systemDict'
import { getErrorMessage } from '@/utils/error'

const HAN = /\u4e00-\u9fa5/

/**
 * 右侧字典项列表的取数与分页。
 * 只依赖当前选中的类型编码：没选类型时清空列表；关键词按字符类型二选一（中文走 name，其余走 code）。
 */
export function useDictItemList(currentCode: Ref<string>) {
  const items = ref<DictItem[]>([])
  const total = ref(0)
  const loading = ref(false)
  const itemLoadError = ref(false)
  const keyword = ref('')
  const page = reactive({ pageNum: 1, pageSize: 10 })

  const pagination = computed(() => ({
    current: page.pageNum,
    pageSize: page.pageSize,
    total: total.value,

    pageSizeOptions: ['10', '20', '50'],

    size: 'small' as const
  }))

  async function fetch() {
    if (!currentCode.value) {
      items.value = []
      total.value = 0
      return
    }
    loading.value = true
    try {
      const params: DictQuery = {
        dictTypeCode_eq: currentCode.value,
        pageNum: page.pageNum,
        pageSize: page.pageSize
      }
      const query = keyword.value.trim()
      if (query) {
        // 后端 code / name 都是 like 且互 AND：同时传时中文关键词必然 0 条，按字符类型只发一个
        if (HAN.test(query)) {
          params.name = query
        } else {
          params.code = query
        }
      }
      const res = await pageDictItems(params)
      items.value = res.data?.list ?? []
      total.value = res.data?.total ?? 0
      itemLoadError.value = false
    } catch (e) {
      items.value = []
      total.value = 0
      itemLoadError.value = true
      message.error(getErrorMessage(e))
    } finally {
      loading.value = false
    }
  }

  function search() {
    page.pageNum = 1
    fetch()
  }

  function reset() {
    if (!keyword.value) return
    keyword.value = ''
    page.pageNum = 1
    page.pageSize = 10
    fetch()
  }

  function onPageChange(current = 1, pageSize = 20) {
    page.pageNum = current ?? 1
    page.pageSize = pageSize ?? 10
    fetch()
  }

  /** 只清列表与总数，不动筛选条件（类型树取空时用） */
  function clear() {
    items.value = []
    total.value = 0
  }

  /** 换类型时清空关键词并回到第一页，但保留每页条数 */
  function resetQuery() {
    keyword.value = ''
    page.pageNum = 1
  }

  return {
    items,
    total,
    loading,
    itemLoadError,
    keyword,
    page,
    pagination,
    fetch,
    search,
    reset,
    onPageChange,
    clear,
    resetQuery,
  }
}
