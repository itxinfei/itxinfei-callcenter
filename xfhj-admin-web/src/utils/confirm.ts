import { Modal } from 'ant-design-vue'
import type { ModalFuncProps } from 'ant-design-vue'

/** 二次确认统一宽度：480 只放一句后果和两个按钮 */
const CONFIRM_WIDTH = 480

/**
 * 危险/重要操作的二次确认。
 * 统一宽度、居中、按钮文案，默认确认键为危险色；普通启用类操作传 okType: 'primary'。
 */
export function confirmAction(options: ModalFuncProps) {
  return Modal.confirm({
    width: CONFIRM_WIDTH,
    centered: true,
    okText: '确定',
    cancelText: '取消',
    okType: 'danger',
    ...options
  })
}
