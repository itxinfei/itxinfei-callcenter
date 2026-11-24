import { ref } from 'vue'
import { listButtonCodes } from '@/apis/systemMenu'

/** 当前用户可用的后端按钮/接口编码，登录后只拉一次 */
const codes = ref<Set<string>>(new Set())
const ready = ref(false)
let pending: Promise<void> | null = null

/** 切换账号或重新登录时清空，避免沿用上一个用户的权限 */
export function resetPermissions() {
  codes.value = new Set()
  ready.value = false
  pending = null
}

/**
 * 拉取当前用户按钮权限。
 * 失败时保持未就绪，hasPermission 会按“可用”处理，避免接口抖动把整页按钮隐藏；
 * 真正的权限边界仍由后端 @Function 兜底。
 */
export async function ensurePermissions(force = false) {
  if (pending && !force) return pending
  if (ready.value && !force) return
  pending = (async () => {
    try {
      const res = await listButtonCodes()
      codes.value = new Set((res.data ?? []).map((code) => String(code)))
      ready.value = true
    } catch {
      ready.value = false
    } finally {
      pending = null
    }
  })()
  return pending
}

/** 未传 code 视为公开操作；数组表示满足任意一个即可 */
export function hasPermission(required?: string | string[]) {
  if (!required || (Array.isArray(required) && required.length === 0)) return true
  if (!ready.value) return true
  const list = Array.isArray(required) ? required : [required]
  return list.some((code) => codes.value.has(code))
}

/** 供开发调试或权限页展示当前已加载编码 */
export function currentPermissionCodes() {
  return codes.value
}
