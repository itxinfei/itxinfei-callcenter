import { nextTick, reactive } from 'vue'

export type FieldErrors = Record<string, string>

/**
 * 表单行内校验：把「不能为空 / 格式不对」这类提示挂到对应字段上，而不是只弹一个顶部 toast。
 *
 * 用法：
 *   const { fail, reset: resetFieldErrors, status, help } = useFieldErrors()
 *   submit 里：if (!form.seatNo?.trim()) return fail('seatNo', '工号不能为空')
 *   模板里：  <a-form-item label="工号" :validate-status="status('seatNo')" :help="help('seatNo')">
 *
 * fail() 会清掉上一轮错误、挂上当前字段，并把第一个标红字段滚进视野；返回 true 方便 `return fail(...)`。
 */
export function useFieldErrors() {
  const fieldErrors = reactive<FieldErrors>({})

  function reset() {
    Object.keys(fieldErrors).forEach((key) => delete fieldErrors[key])
  }

  function fail(field: string, message: string) {
    reset()
    fieldErrors[field] = message
    nextTick(() => {
      const target = document.querySelector(
        '.ant-modal .ant-form-item-has-error, .ant-drawer .ant-form-item-has-error'
      )
      target?.scrollIntoView({ block: 'center' })
    })
    return true
  }

  const status = (field: string) => (fieldErrors[field] ? ('error' as const) : undefined)
  const help = (field: string) => fieldErrors[field]

  return { fieldErrors, fail, reset, status, help }
}
