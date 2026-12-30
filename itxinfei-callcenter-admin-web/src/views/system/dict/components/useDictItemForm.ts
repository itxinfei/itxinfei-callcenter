import { reactive, ref, type Ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  deleteDicts,
  pageDictItems,
  saveDict,
  stopDict,
  type DictItem
} from '@/apis/systemDict'
import { getErrorMessage } from '@/utils/error'
import type { Id } from '@/apis/types'
import type { DictItemForm } from './dictTypes'

interface UseDictItemFormOptions {
  /** 当前选中的类型编码 */
  currentCode: Ref<string>
  /** 当前页字典项，新增时用来算默认排序值 */
  items: Ref<DictItem[]>
  /** 分页状态，删除末条时回退一页 */
  page: { pageNum: number; pageSize: number }
  /** 启停 / 删除后原地刷新列表 */
  reloadItems: () => void
}

/**
 * 字典项弹层与行内操作：语言选项、打开 / 提交、停用启用、删除确认。
 * 列表刷新由页面注入，保证增删改后取数口径不变。
 */
export function useDictItemForm(options: UseDictItemFormOptions) {
  const itemDialogOpen = ref(false)
  const itemDialogLoading = ref(false)
  const itemEditing = ref<DictItem | null>(null)
  const itemParent = ref<{ parentId: Id | null; dictLevel: number | null }>({ parentId: null, dictLevel: null })

  const itemForm = reactive<DictItemForm>({
    code: '',
    name: '',
    locale: 'zh-CN',
    sortNum: 0,
    note: '',
    isStop: false
  })

  const localeOptions = ref<Array<{ label: string; value: string }>>([
    { label: '中文', value: 'zh-CN' },
    { label: '英文', value: 'en-US' }
  ])

  async function loadLocaleOptions() {
    try {
      const res = await pageDictItems({ dictTypeCode_eq: 'YYZL', pageNum: 1, pageSize: 50 })
      const list = res.data?.list ?? []
      if (list.length) {
        localeOptions.value = list.map((item) => ({ label: item.name, value: item.code }))
      }
    } catch {
      // 取不到就保留默认中英两项，不阻塞字典管理
    }
  }

  function resetItemForm() {
    itemForm.code = ''
    itemForm.name = ''
    itemForm.locale = 'zh-CN'
    itemForm.sortNum = 0
    itemForm.note = ''
    itemForm.isStop = false
  }

  function open(record?: DictItem) {
    if (!options.currentCode.value) {
      message.warning('请先选择左侧的字典类型')
      return
    }
    resetItemForm()
    itemEditing.value = null
    itemParent.value = { parentId: null, dictLevel: null }
    if (record) {
      itemEditing.value = record
      itemForm.code = record.code
      itemForm.name = record.name
      itemForm.locale = record.locale || 'zh-CN'
      itemForm.sortNum = record.sortNum ?? 0
      itemForm.note = record.note ?? ''
      itemForm.isStop = Boolean(record.isStop)
      itemParent.value = { parentId: record.parentId ?? null, dictLevel: record.dictLevel ?? null }
    } else {
      const maxSort = options.items.value.reduce((max, item) => Math.max(max, item.sortNum ?? 0), 0)
      itemForm.sortNum = maxSort + 10
    }
    itemDialogOpen.value = true
  }

  async function submit() {
    const code = itemForm.code.trim()
    const name = itemForm.name.trim()
    if (!code) {
      message.warning('字典编码不能为空')
      return
    }
    if (!/^[A-Za-z0-9._:-]{1,64}$/.test(code)) {
      message.warning('字典编码只能包含字母、数字、点、下划线、冒号、短横线，最长 64 位')
      return
    }
    if (!name) {
      message.warning('字典名称不能为空')
      return
    }
    if (!options.currentCode.value) return
    itemDialogLoading.value = true
    try {
      const payload: DictItem = {
        dictTypeCode: options.currentCode.value,
        code,
        name,
        locale: itemForm.locale,
        sortNum: Number(itemForm.sortNum) || 0,
        note: itemForm.note.trim() || undefined,
        isStop: itemForm.isStop,
        // 后端 updateById 会把 null 一起写回，parentId 丢了该条就会从顶级列表里消失
        parentId: itemParent.value.parentId ?? -1,
        dictLevel: itemParent.value.dictLevel ?? undefined
      }
      if (itemEditing.value) {
        payload.id = itemEditing.value.id
        await saveDict(payload)
        message.success('字典项已更新')
      } else {
        await saveDict(payload)
        message.success('字典项已创建')
      }
      itemDialogOpen.value = false
      options.reloadItems()
    } catch (e) {
      message.error(getErrorMessage(e))
    } finally {
      itemDialogLoading.value = false
    }
  }

  function toggleStop(record: DictItem) {
    if (record.id === undefined) return
    const next = !record.isStop
    confirmAction({
      title: next ? '停用字典项' : '启用字典项',
      content: next
        ? `停用后「${record.name}」不再出现在下拉列表，历史数据不受影响。`
        : `启用后「${record.name}」会重新出现在下拉列表。`,
      okText: next ? '停用' : '启用',
      okType: next ? 'danger' : 'primary',
      async onOk() {
        try {
          await stopDict(record.id as Id, next)
          message.success(next ? '字典项已停用' : '字典项已启用')
          options.reloadItems()
        } catch (e) {
          message.error(getErrorMessage(e))
        }
      }
    })
  }

  function remove(record: DictItem) {
    if (record.id === undefined) return
    confirmAction({
      title: '删除字典项',
      content: `确认删除「${record.name}」？删除后使用该编码的配置会取不到值。彻底删除，不可恢复。`,
      okText: '删除',
      okType: 'danger',
      async onOk() {
        try {
          await deleteDicts(String(record.id))
          message.success('字典项已删除')
          if (options.items.value.length === 1 && options.page.pageNum > 1) options.page.pageNum -= 1
          options.reloadItems()
        } catch (e) {
          message.error(getErrorMessage(e))
        }
      }
    })
  }

  function localeLabel(record: DictItem) {
    if (record.params?.locale) return record.params.locale
    const code = record.locale || ''
    if (!code) return '—'
    return localeOptions.value.find((option) => option.value === code)?.label ?? code
  }

  return {
    itemDialogOpen,
    itemDialogLoading,
    itemEditing,
    itemForm,
    localeOptions,
    localeLabel,
    loadLocaleOptions,
    open,
    submit,
    toggleStop,
    remove,
  }
}
