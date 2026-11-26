import { reactive } from 'vue'
import { getUser } from '@/utils/auth'

/** 分组展开策略：只开当前分组 / 全部展开 */
export type NavExpand = 'current' | 'all'

export interface NavPrefs {
  expand: NavExpand
  /** 侧栏是否收成 64px 图标条 */
  collapsed: boolean
  /** 常用菜单，存路由 path，最多 6 个 */
  favorites: string[]
}

export const MAX_FAVORITES = 6

/** 默认给四个高频页面，用户可在「导航设置」里换成自己的 */
const DEFAULT_PREFS: NavPrefs = {
  expand: 'current',
  collapsed: false,
  favorites: ['/calling/workbench', '/calling/cdr', '/calling/outbound', '/calling/monitor']
}

/** 按登录账号分仓，换账号不串偏好 */
function storageKey() {
  return `xfhj-nav-prefs:${getUser()?.loginId || 'anonymous'}`
}

function load(): NavPrefs {
  const raw = localStorage.getItem(storageKey())
  if (!raw) return { ...DEFAULT_PREFS }
  try {
    const parsed = JSON.parse(raw) as Partial<NavPrefs>
    return {
      expand: parsed.expand === 'all' ? 'all' : 'current',
      collapsed: parsed.collapsed === true,
      favorites: Array.isArray(parsed.favorites)
        ? parsed.favorites.filter((item): item is string => typeof item === 'string').slice(0, MAX_FAVORITES)
        : [...DEFAULT_PREFS.favorites]
    }
  } catch {
    return { ...DEFAULT_PREFS }
  }
}

export const navPrefs = reactive<NavPrefs>(load())

export function saveNavPrefs(next: NavPrefs) {
  navPrefs.expand = next.expand
  navPrefs.collapsed = next.collapsed
  navPrefs.favorites = [...next.favorites].slice(0, MAX_FAVORITES)
  localStorage.setItem(storageKey(), JSON.stringify(navPrefs))
}

export function resetNavPrefs() {
  saveNavPrefs({ ...DEFAULT_PREFS, favorites: [...DEFAULT_PREFS.favorites] })
}

export { DEFAULT_PREFS }
