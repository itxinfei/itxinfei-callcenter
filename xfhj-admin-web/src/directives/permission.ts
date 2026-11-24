import { watchEffect, type DirectiveBinding } from 'vue'
import { hasPermission } from '@/utils/permission'

type PermissionValue = string | string[] | undefined

const stops = new WeakMap<HTMLElement, () => void>()

/**
 * 按钮级权限指令。
 * 用法：v-permission="'SYSTEM_USER_ADD'" 或 v-permission="['SYSTEM_USER_ADD','SYSTEM_USER_UPDATE']"。
 * 只控制界面展示，不替代后端 @Function 校验。
 */
export const permission = {
  mounted(el: HTMLElement, binding: DirectiveBinding<PermissionValue>) {
    const stop = watchEffect(() => {
      el.hidden = !hasPermission(binding.value)
    })
    stops.set(el, stop)
  },
  unmounted(el: HTMLElement) {
    stops.get(el)?.()
    stops.delete(el)
  }
}
