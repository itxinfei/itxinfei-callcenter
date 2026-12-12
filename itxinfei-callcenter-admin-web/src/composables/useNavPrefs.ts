import { reactive } from 'vue'
import { getUser } from '@/utils/auth'

/** 分组展开策略：只开当前分组 / 全部展开 */
export type NavExpand = 'current' | 'all'

export interface NavPrefs {
  expand: NavExpand
  /** 侧栏是否收成 64px 图标条 */
  collapsed: boolean
}

const DEFAULT_PREFS: NavPrefs = {
  expand: 'current',
  collapsed: false
}

/** 按登录账号分仓，换账号不串偏好 */
function storageKey() {
  return `itxinfei-callcenter-nav-prefs:${getUser()?.loginId || 'anonymous'}`
}

function load(): NavPrefs {
  const raw = localStorage.getItem(storageKey())
  if (!raw) return { ...DEFAULT_PREFS }
  try {
    const parsed = JSON.parse(raw) as Partial<NavPrefs>
    return {
      expand: parsed.expand === 'all' ? 'all' : 'current',
      collapsed: parsed.collapsed === true
    }
  } catch {
    return { ...DEFAULT_PREFS }
  }
}

export const navPrefs = reactive<NavPrefs>(load())

export function saveNavPrefs(next: NavPrefs) {
  navPrefs.expand = next.expand
  navPrefs.collapsed = next.collapsed
  localStorage.setItem(storageKey(), JSON.stringify(navPrefs))
}

export function resetNavPrefs() {
  saveNavPrefs({ ...DEFAULT_PREFS })
}

export { DEFAULT_PREFS }
