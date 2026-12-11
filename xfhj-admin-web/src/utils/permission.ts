import { ref } from 'vue'
import { listButtonCodes, listMenuTree, type MenuTreeNode } from '@/apis/systemMenu'

/** 当前用户可用的后端按钮/接口编码，登录后只拉一次 */
const codes = ref<Set<string>>(new Set())
const ready = ref(false)

/** 当前用户已授权菜单的编码集合（listMenuTree 递归汇总） */
const menuCodes = ref<Set<string>>(new Set())
const menuReady = ref(false)

let pending: Promise<void> | null = null

function collectMenuCodes(nodes: MenuTreeNode[] | undefined, into: Set<string>): void {
  for (const node of nodes ?? []) {
    if (node.code) into.add(String(node.code))
    if (node.children?.length) collectMenuCodes(node.children, into)
  }
}

/** 切换账号或重新登录时清空，避免沿用上一个用户的权限 */
export function resetPermissions() {
  codes.value = new Set()
  ready.value = false
  menuCodes.value = new Set()
  menuReady.value = false
  pending = null
}

/**
 * 拉取当前用户按钮权限。
 * 失败时保持未就绪，hasPermission 会按“可用”处理，避免接口抖动把整页按钮隐藏；
 * 真正的权限边界仍由后端 @Function 兜底。
 */
export async function ensurePermissions(force = false) {
  if (pending && !force) return pending
  if (ready.value && menuReady.value && !force) return
  pending = (async () => {
    const [buttons, menus] = await Promise.allSettled([listButtonCodes(), listMenuTree()])

    if (buttons.status === 'fulfilled') {
      codes.value = new Set((buttons.value.data ?? []).map((code) => String(code)))
      ready.value = true
    } else {
      ready.value = false
    }

    if (menus.status === 'fulfilled') {
      const collected = new Set<string>()
      collectMenuCodes(menus.value.data, collected)
      menuCodes.value = collected
      menuReady.value = true
    } else {
      menuReady.value = false
    }

    pending = null
  })()
  return pending
}

/** 未传 code 视为公开操作；数组表示满足任意一个即可 */
export function hasPermission(required?: string | string[]) {
  if (!required || (Array.isArray(required) && required.length === 0)) return true
  // 权限未就绪一律隐藏，就绪后再判定——避免越权按钮短暂可见
  if (!ready.value) return false
  const list = Array.isArray(required) ? required : [required]
  return list.some((code) => codes.value.has(code))
}

/**
 * 菜单可见性判据。
 * 未传 code 视为公开入口；接口未就绪时隐藏（与按钮级权限同策略），
 * 真正的边界仍由后端 function URL 拦截兜底。
 */
export function hasMenuPermission(code?: string): boolean {
  if (!code) return true
  if (!menuReady.value) return false
  return menuCodes.value.has(code)
}

/** 菜单权限是否已加载完成；路由门禁用它区分「确认无权限」与「接口未就绪」 */
export function isMenuReady(): boolean {
  return menuReady.value
}

/** 供开发调试或权限页展示当前已加载编码 */
export function currentPermissionCodes() {
  return codes.value
}
