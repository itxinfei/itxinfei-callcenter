import { computed, ref } from 'vue'
import { listTrunks, type CallTrunk } from '@/apis/trunk'
import {
  listNumberPoolNumbers,
  listNumberPools,
  type NumberPool,
  type NumberPoolRel
} from '@/apis/number'
import type { Id } from '@/apis/types'

/**
 * 计费对象（线路 / 号码）名称解析。
 *
 * 后端费率与账单只存 dimension + targetId，页面要显示成「哪条线路、哪个号码」，
 * 两份数据都从线路与号码池接口现取，避免为了显示名字再开后端字段。
 * 号码要落在哪个池子里也得知道，所以一次把池内号码全拉下来建索引。
 */
export function useBillingTargets() {
  const trunks = ref<CallTrunk[]>([])
  const pools = ref<NumberPool[]>([])
  /** 池子里的号码明细：key 为 String(poolId) */
  const numbersByPool = ref<Record<string, NumberPoolRel[]>>({})
  const loaded = ref(false)
  const loadFailed = ref(false)

  async function load(force = false): Promise<boolean> {
    if (loaded.value && !force) return true
    try {
      const [trunkRes, poolRes] = await Promise.all([listTrunks(), listNumberPools()])
      const nextTrunks = trunkRes.data ?? []
      const nextPools = poolRes.data ?? []
      // 单个池子取号失败不影响其它池子，取不到就当空池，页面仍能用 ID 兜底显示
      const entries = await Promise.all(
        nextPools.map(async (pool) => {
          try {
            const res = await listNumberPoolNumbers(pool.id as Id)
            return [String(pool.id), res.data ?? []] as const
          } catch {
            return [String(pool.id), [] as NumberPoolRel[]] as const
          }
        })
      )
      trunks.value = nextTrunks
      pools.value = nextPools
      numbersByPool.value = Object.fromEntries(entries)
      loaded.value = true
      loadFailed.value = false
      return true
    } catch {
      loadFailed.value = true
      return false
    }
  }

  const trunkMap = computed(() => new Map(trunks.value.map((item) => [String(item.id), item])))

  const poolMap = computed(() => new Map(pools.value.map((item) => [String(item.id), item])))

  /** 号码 ID -> 号码信息（含所属池名），用于列表显示 */
  const numberMap = computed(() => {
    const map = new Map<string, { phone: string; poolName: string }>()
    Object.entries(numbersByPool.value).forEach(([poolId, rels]) => {
      const poolName = poolMap.value.get(poolId)?.name ?? ''
      rels.forEach((rel) => {
        map.set(String(rel.numberId), { phone: rel.phone, poolName })
      })
    })
    return map
  })

  /** 号码 ID -> 池子 ID，编辑费率时要回填级联选择 */
  const poolIdOfNumber = computed(() => {
    const map = new Map<string, string>()
    Object.entries(numbersByPool.value).forEach(([poolId, rels]) => {
      rels.forEach((rel) => map.set(String(rel.numberId), poolId))
    })
    return map
  })

  const trunkOptions = computed(() =>
    trunks.value.map((item) => ({
      label: `${item.name}（${item.endpoint || `trunk_${item.id}`}）`,
      value: String(item.id)
    }))
  )

  const poolOptions = computed(() =>
    pools.value.map((item) => ({ label: item.name, value: String(item.id) }))
  )

  function numberOptions(poolId?: string) {
    const rels = poolId ? (numbersByPool.value[poolId] ?? []) : []
    return rels.map((rel) => ({ label: `${rel.phone}${rel.enabled === false ? '（停用）' : ''}`, value: String(rel.numberId) }))
  }

  /** 列表里的对象列：找不到名字时退回 #ID，不显示空白 */
  function targetLabel(dimension: string | undefined, targetId: number | string | undefined) {
    const id = targetId === undefined || targetId === null ? '' : String(targetId)
    if (!id) return '—'
    if (dimension === 'NUMBER') {
      const hit = numberMap.value.get(id)
      return hit ? `${hit.phone}（${hit.poolName || '号码池'}）` : `#${id}`
    }
    const trunk = trunkMap.value.get(id)
    return trunk?.name || `#${id}`
  }

  return {
    trunks,
    pools,
    loaded,
    loadFailed,
    load,
    trunkMap,
    poolMap,
    numberMap,
    poolIdOfNumber,
    trunkOptions,
    poolOptions,
    numberOptions,
    targetLabel
  }
}
