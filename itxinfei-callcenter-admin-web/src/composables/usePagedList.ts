import { reactive, ref, type Ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { getErrorMessage } from '@/utils/error'

/**
 * 通用分页取数：把各列表页重复的「query + loading + 取数 + 错误口径」收在一处。
 *
 * 约定：
 * - fetcher 收到完整 query（含 pageNum/pageSize），返回 `{ list, total }`；
 * - 失败时清空列表、置 loadError，并弹统一错误提示（页面需要额外处理可传 onError）；
 * - search 固定回到第一页；reset 用 initialQuery 覆盖回初始条件。
 */
export function usePagedList<
  TQuery extends { pageNum: number; pageSize: number },
  TRow
>(options: {
  fetcher: (query: TQuery) => Promise<{ list?: TRow[] | null; total?: number | null }>
  initialQuery: TQuery
  /** 取数失败后的附加动作（如清筛选态）；错误提示已由本组合式函数统一弹出 */
  onError?: () => void
}) {
  const loading = ref(false)
  const loadError = ref(false)
  const list: Ref<TRow[]> = ref([])
  const total = ref(0)
  const query = reactive({ ...options.initialQuery }) as TQuery

  async function reload() {
    loading.value = true
    loadError.value = false
    try {
      const res = await options.fetcher(query)
      list.value = res.list ?? []
      total.value = res.total ?? 0
    } catch (e) {
      list.value = []
      total.value = 0
      loadError.value = true
      message.error(getErrorMessage(e))
      options.onError?.()
    } finally {
      loading.value = false
    }
  }

  function search() {
    query.pageNum = 1
    return reload()
  }

  async function reset() {
    Object.assign(query, options.initialQuery)
    query.pageNum = 1
    return reload()
  }

  function onPageChange(current = 1, pageSize = 20) {
    query.pageNum = current ?? 1
    query.pageSize = pageSize ?? 20
    return reload()
  }

  return { loading, loadError, list, total, query, reload, search, reset, onPageChange }
}
