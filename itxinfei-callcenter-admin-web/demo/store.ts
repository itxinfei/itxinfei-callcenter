/**
 * 作者：心飞为你飞
 * 主页：https://gitee.com/itxinfei
 * 仓库：https://gitee.com/itxinfei/callcenter
 * 描述：演示站本地持久化层——把演示数据存在浏览器里，刷新、跳页都不丢
 */

import type { DemoSeed } from './types'

/** 存储键：带版本号，字段结构一变就换键，旧数据自动作废，避免脏数据把页面搞崩 */
const STORAGE_KEY = 'itxinfei-callcenter:demo:admin:v2'
const SCHEMA_VERSION = 2
/** 上一版键：v1 只有 seats/cdr/outbound，首次升级到 v2 时把它们迁过来，其余域用种子 */
const LEGACY_STORAGE_KEY = 'itxinfei-callcenter:demo:admin:v1'

/** 演示站的全部可变数据，相当于一个放在浏览器里的迷你数据库 */
export interface DemoState extends DemoSeed {
  version: number
  /** 最近一次写入时间 */
  savedAt: string
}

let cached: DemoState | null = null
let storage: Storage | null | undefined

/** localStorage 是否可用：隐私模式、配额满、被策略禁用都会让它不可用 */
function getStorage(): Storage | null {
  if (storage !== undefined) return storage
  try {
    const s = window.localStorage
    const probe = '__xf_demo_probe__'
    s.setItem(probe, '1')
    s.removeItem(probe)
    storage = s
  } catch {
    storage = null
  }
  return storage
}

/** 能不能真正持久化（不能时退回内存态，页面照常可用，只是刷新后复原） */
export function isPersistent(): boolean {
  return getStorage() !== null
}

function readFromStorage(): DemoState | null {
  const s = getStorage()
  if (!s) return null
  try {
    const raw = s.getItem(STORAGE_KEY)
    if (!raw) return null
    const parsed = JSON.parse(raw) as DemoState
    if (!parsed || parsed.version !== SCHEMA_VERSION) {
      s.removeItem(STORAGE_KEY)
      return null
    }
    return parsed
  } catch {
    return null
  }
}

/** v1 → v2 迁移：旧数据只有坐席/话单/外呼三表，原样搬过来，新域仍用种子 */
function readLegacySlice(): Partial<DemoSeed> | null {
  const s = getStorage()
  if (!s) return null
  try {
    const raw = s.getItem(LEGACY_STORAGE_KEY)
    if (!raw) return null
    const parsed = JSON.parse(raw) as Partial<DemoSeed> & { version?: number }
    if (!parsed || parsed.version !== 1) return null
    return { seats: parsed.seats ?? [], cdr: parsed.cdr ?? [], outbound: parsed.outbound ?? [] }
  } catch {
    return null
  }
}

function writeToStorage(state: DemoState): void {
  const s = getStorage()
  if (!s) return
  try {
    s.setItem(STORAGE_KEY, JSON.stringify(state))
  } catch {
    // 配额写满：退回内存态，不打断当前操作
  }
}

/** 初始化：首次访问写入种子样例，之后一直读写浏览器里的那一份 */
export function bootstrap(seed: () => Omit<DemoState, 'version' | 'savedAt'>): void {
  if (cached) return
  const fresh = seed()
  const stored = readFromStorage()
  if (stored) {
    cached = { ...fresh, ...stored, version: SCHEMA_VERSION }
    return
  }
  // 首次运行（或从 v1 升级）：种子打底，旧版三表覆盖回来，避免升级瞬间数据看起来被清空
  const legacy = readLegacySlice()
  cached = { ...fresh, ...(legacy ?? {}), version: SCHEMA_VERSION, savedAt: new Date().toISOString() }
  writeToStorage(cached)
}

/** 合并式更新：patch 的字段直接覆盖进来，返回最新 state（各模块写入时用它） */
export function patch(patchArg: Partial<DemoState>): DemoState {
  if (!cached) throw new Error('demo store 尚未初始化')
  Object.assign(cached, patchArg)
  return cached
}

/** 取当前数据（所有接口都从这一份里读写，保证状态一致） */
export function getState(): DemoState {
  if (!cached) throw new Error('demo store 尚未初始化')
  return cached
}

/** 改完调用：立即落盘，标注写入时间 */
export function commit(): void {
  if (!cached) return
  cached.savedAt = new Date().toISOString()
  writeToStorage(cached)
}

/**
 * 一键复原：清掉浏览器里的演示数据，回到出厂样例（由调用方负责刷新页面）。
 * v1/v2 两个键都要清：只清当前键的话，bootstrap 会把 v1 旧三表当迁移数据读回来，
 * 表现为「重置完旧的坐席/话单/外呼又活了」。
 */
export function resetDemoData(): void {
  const s = getStorage()
  if (s) {
    for (const key of [STORAGE_KEY, LEGACY_STORAGE_KEY]) {
      try {
        s.removeItem(key)
      } catch {
        // 清不掉就保持现状，不影响页面
      }
    }
  }
  cached = null
}

export const DEMO_STORAGE_KEY = STORAGE_KEY
