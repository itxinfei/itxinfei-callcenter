import { computed, reactive, ref, type ComputedRef, type Ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import {
  addDictType,
  deleteDictTypes,
  getDictType,
  updateDictType,
  type DictTypeNode
} from '@/apis/systemDict'
import { getErrorMessage } from '@/utils/error'
import type { DictTypeForm, FlatType } from './dictTypes'

interface UseDictTypeFormOptions {
  /** 类型树摊平结果，用于上级类型下拉 */
  flatTypes: ComputedRef<FlatType[]>
  /** 当前选中类型，删除确认用 */
  currentType: ComputedRef<DictTypeNode | null>
  /** 当前类型编码，创建成功后回填 */
  currentCode: Ref<string>
  /** 类型保存 / 删除后重新拉树，keepCurrent 口径与页面一致 */
  reloadTypes: (keepCurrent?: boolean) => Promise<void> | void
}

/**
 * 字典类型弹层：打开 / 提交 / 删除确认。
 * 保存与删除后的重新拉取由页面注入，保证类型与字典项两级联动不变。
 */
export function useDictTypeForm(options: UseDictTypeFormOptions) {
  const typeDialogOpen = ref(false)
  const typeDialogLoading = ref(false)
  const typeEditing = ref<DictTypeNode | null>(null)
  const typeFormParentExcluded = ref<Set<string>>(new Set())

  const typeForm = reactive<DictTypeForm>({
    dictTypeName: '',
    dictTypeCode: '',
    parentId: '-1',
    sortNum: 0,
    isTree: false,
    delEnabled: false,
    note: ''
  })

  function collectSubtreeIds(node: DictTypeNode, into: Set<string>) {
    if (node.id !== undefined) into.add(String(node.id))
    node.children?.forEach((child) => collectSubtreeIds(child, into))
  }

  const typeParentOptions = computed(() => {
    const list: Array<{ label: string; value: string }> = [{ label: '顶级类型', value: '-1' }]
    for (const { node, depth } of options.flatTypes.value) {
      if (node.id === undefined) continue
      if (typeFormParentExcluded.value.has(String(node.id))) continue
      list.push({ label: `${'　'.repeat(depth)}${node.dictTypeName}`, value: String(node.id) })
    }
    return list
  })

  function resetTypeForm() {
    typeForm.dictTypeName = ''
    typeForm.dictTypeCode = ''
    typeForm.parentId = '-1'
    typeForm.sortNum = 0
    typeForm.isTree = false
    typeForm.delEnabled = false
    typeForm.note = ''
  }

  async function open(node?: DictTypeNode | null) {
    resetTypeForm()
    typeEditing.value = null
    typeFormParentExcluded.value = new Set()
    if (node && node.id !== undefined) {
      try {
        const res = await getDictType(node.id)
        const detail = res.data ?? node
        typeEditing.value = detail
        typeForm.dictTypeName = detail.dictTypeName ?? ''
        typeForm.dictTypeCode = detail.dictTypeCode ?? node.dictTypeCode
        typeForm.parentId = detail.parentId === undefined || detail.parentId === null || Number(detail.parentId) < 0
          ? '-1'
          : String(detail.parentId)
        typeForm.sortNum = detail.sortNum ?? 0
        typeForm.isTree = Boolean(detail.isTree)
        typeForm.delEnabled = Boolean(detail.delEnabled)
        typeForm.note = detail.note ?? ''
        const excluded = new Set<string>()
        collectSubtreeIds(detail, excluded)
        typeFormParentExcluded.value = excluded
      } catch (e) {
        message.error(getErrorMessage(e))
        return
      }
    } else {
      typeForm.parentId = '-1'
    }
    typeDialogOpen.value = true
  }

  async function submit() {
    const name = typeForm.dictTypeName.trim()
    if (!name) {
      message.warning('类型名称不能为空')
      return
    }
    const code = typeForm.dictTypeCode.trim()
    if (!typeEditing.value) {
      if (!code) {
        message.warning('类型编码不能为空')
        return
      }
      if (!/^[A-Za-z][A-Za-z0-9_]{0,49}$/.test(code)) {
        message.warning('类型编码需字母开头，只能包含字母、数字、下划线，最长 50 位')
        return
      }
    }
    typeDialogLoading.value = true
    try {
      const payload: Partial<DictTypeNode> = {
        dictTypeName: name,
        sortNum: Number(typeForm.sortNum) || 0,
        isTree: typeForm.isTree,
        delEnabled: typeForm.delEnabled,
        parentId: typeForm.parentId === '-1' ? -1 : typeForm.parentId,
        note: typeForm.note.trim() || undefined
      }
      if (typeEditing.value) {
        payload.id = typeEditing.value.id
        // 编码不提交：后端改 code 会连带改该类型下所有字典项，误改会打断引用
        await updateDictType(payload)
        message.success('字典类型已更新')
        typeDialogOpen.value = false
        options.reloadTypes(true)
      } else {
        payload.dictTypeCode = code
        await addDictType(payload)
        message.success('字典类型已创建')
        typeDialogOpen.value = false
        options.currentCode.value = code
        options.reloadTypes(true)
      }
    } catch (e) {
      message.error(getErrorMessage(e))
    } finally {
      typeDialogLoading.value = false
    }
  }

  function remove() {
    const node = options.currentType.value
    if (!node || node.id === undefined) return
    if (!node.delEnabled) {
      message.warning('该类型没有开启「允许删除」，请先在类型设置里开启再删除')
      return
    }
    confirmAction({
      title: '删除字典类型',
      content: `确认删除「${node.dictTypeName}」？该类型下全部字典项会一并删除，引用它的下拉列表将变空。彻底删除，不可恢复。`,
      okText: '删除',
      okType: 'danger',
      async onOk() {
        try {
          await deleteDictTypes(String(node.id))
          message.success('字典类型已删除')
          options.currentCode.value = ''
          await options.reloadTypes(false)
        } catch (e) {
          message.error(getErrorMessage(e))
        }
      }
    })
  }

  return {
    typeDialogOpen,
    typeDialogLoading,
    typeEditing,
    typeForm,
    typeParentOptions,
    open,
    submit,
    remove,
  }
}
