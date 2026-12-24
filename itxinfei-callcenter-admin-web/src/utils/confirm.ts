import { ElMessageBox } from 'element-plus'

export interface ConfirmActionOptions {
  title?: string
  content?: string
  okText?: string
  cancelText?: string
  /** 危险操作给 danger（红），普通启用类操作给 primary */
  okType?: 'primary' | 'danger'
  onOk?: () => void | Promise<void>
}

/**
 * 危险/重要操作的二次确认。
 * 统一宽度、按钮文案，默认确认键为危险色；普通启用类操作传 okType: 'primary'。
 * 取消/关闭会 reject，调用方按 Element Plus ElMessageBox 的 try/catch 口径处理。
 */
export function confirmAction(options: ConfirmActionOptions) {
  const { title, content, okText, cancelText, okType = 'danger', onOk } = options
  return ElMessageBox.confirm(content ?? '', title ?? '', {
    confirmButtonText: okText ?? '确定',
    cancelButtonText: cancelText ?? '取消',
    type: 'warning',
    distinguishCancelAndClose: true,
    customClass: `xf-confirm${okType === 'danger' ? ' xf-confirm--danger' : ''}`
  }).then(() => (onOk ? onOk() : undefined))
}
