/** 技能组候选常量：原 index.vue 下沉，供列表窗格与表单抽屉共用 */
const STRATEGY_OPTIONS = [
  { label: '随机', value: 0 },
  { label: '轮询', value: 1 },
  { label: '最长空闲', value: 2 },
  { label: '当天最少应答', value: 3 },
  { label: '最长话后时长', value: 4 }
]

const FULL_BUSY_OPTIONS = [
  { label: '排队', value: 0 },
  { label: '溢出', value: 1 },
  { label: '挂机', value: 2 }
]

const OVERFLOW_OPTIONS = [
  { label: '挂机', value: 0 },
  { label: '转 IVR', value: 1 },
  { label: '转技能组', value: 2 },
  { label: '转外线', value: 3 }
]

/**
 * 等待音乐候选：与 PBX 的 musiconhold.conf 已启用类保持一致（default、httpMusic）。
 * 该清单是部署期配置，不是后台可 CRUD 的数据，因此随前端常量维护；
 * 留空表示未配置，后端回落 httpMusic。
 */
const MOH_OPTIONS = [
  { label: 'httpMusic（随机播放，推荐）', value: 'httpMusic' },
  { label: 'default（顺序播放）', value: 'default' }
]

export { FULL_BUSY_OPTIONS, MOH_OPTIONS, OVERFLOW_OPTIONS, STRATEGY_OPTIONS }
