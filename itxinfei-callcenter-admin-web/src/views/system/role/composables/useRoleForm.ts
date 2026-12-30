import { reactive, ref } from 'vue'
import { ElMessage as message } from 'element-plus'
import { confirmAction } from '@/utils/confirm'
import { addRole, deleteRoles, updateRole, type SystemRole } from '@/apis/systemRole'
import { getErrorMessage } from '@/utils/error'
import { useFieldErrors } from '@/composables/useFieldErrors'
import type { Id } from '@/apis/types'

/** 新建 / 编辑 / 删除角色：表单状态与提交，成功后回调用方传入的 fetchTree 刷新树 */
export function useRoleForm(options: { fetchTree: () => void }) {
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
      options.fetchTree()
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
          options.fetchTree()
        } catch (e) {
          message.error(getErrorMessage(e))
        }
      }
    })
  }

  return {
    formVisible,
    formLoading,
    editingId,
    form,
    fieldStatus,
    fieldHelp,
    openCreate,
    openEdit,
    submit,
    confirmRemove
  }
}
