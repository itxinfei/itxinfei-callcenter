<script setup lang="ts">
import { computed } from 'vue'
import { PACING_MIN_SAMPLE, type OutboundStats } from '@/apis/outbound'

const props = defineProps<{
  stats: OutboundStats | null
}>()

// ── 预测拨号展示：数据随 stats 接口下发，这里只做格式化，不重复算公式 ──
// 任务级开关优先，未配置（null）才回落全局
const pacingOn = computed(
  () => (props.stats?.taskPacingEnabled ?? props.stats?.pacingEnabled) === true
)
const pacingSourceText = computed(() => {
  if (props.stats?.taskPacingEnabled == null) return '跟随全局'
  return props.stats.taskPacingEnabled ? '本任务开启' : '本任务关闭'
})
const pacingWarmingUp = computed(() => (props.stats?.sampleSize ?? 0) < PACING_MIN_SAMPLE)
const pacingStateText = computed(() => {
  if (!pacingOn.value) return '未启用'
  return pacingWarmingUp.value ? '样本积累中 · 维持配置并发' : '运行中 · 按接通率动态调并发'
})
const pacingRateText = computed(() => {
  const rate = props.stats?.answerRate
  return rate == null ? '—' : `${Math.round(rate * 100)}%`
})
const pacingTalkText = computed(() => {
  const talk = props.stats?.avgTalkSeconds
  return talk == null ? '—' : `${talk} 秒`
})
const pacingPlanText = computed(() => {
  const planned = props.stats?.plannedConcurrency
  const max = props.stats?.robotNum
  if (planned == null) return '—'
  return max == null ? `${planned} 路` : `${planned} / ${max} 路`
})
// 结果分布占比：分母固定为已拨打，未出结果的组也计入
const distPct = (count: number) => {
  const played = props.stats?.played ?? 0
  return played > 0 ? `${Math.round((count / played) * 100)}%` : '—'
}
</script>

<template>
  <div class="stats">
    <div class="stat">
      <span class="stat__label">总号码</span>
      <span class="stat__value">{{ stats?.total ?? 0 }}</span>
    </div>
    <div class="stat">
      <span class="stat__label">待拨打</span>
      <span class="stat__value">{{ stats?.wait ?? 0 }}</span>
    </div>
    <div class="stat">
      <span class="stat__label">已拨打</span>
      <span class="stat__value">{{ stats?.played ?? 0 }}</span>
    </div>
    <div class="stat">
      <span class="stat__label">拨打中</span>
      <span class="stat__value">{{ stats?.playing ?? 0 }}</span>
    </div>
  </div>

  <!-- 结果分布：与号码列表按「拨打结果」筛选同源，各计数之和等于已拨打 -->
  <div v-if="stats?.resultDist?.length" class="dist">
    <div class="dist__head">
      <span class="dist__title">拨打结果分布</span>
      <span class="dist__hint">合计 {{ stats?.played }} 通</span>
    </div>
    <div class="dist__items">
      <div
        v-for="item in stats?.resultDist"
        :key="item.callResult ?? 'unknown'"
        class="dist__item"
      >
        <span class="dist__label">{{ item.callResultName }}</span>
        <span class="dist__value">{{ item.count }}</span>
        <span class="dist__pct">{{ distPct(item.count) }}</span>
      </div>
    </div>
  </div>

  <!-- 预测拨号：开关与样本由调度器同源的 stats 接口下发，样本不足时如实说明而不是显示空数据 -->
  <div class="pacing" :class="{ 'is-off': !pacingOn }">
    <div class="pacing__head">
      <span class="pacing__title">预测拨号</span>
      <span class="pacing__state">{{ pacingStateText }}</span>
    </div>
    <template v-if="pacingOn">
      <div class="pacing__items">
        <div class="pacing__item">
          <span class="pacing__label">样本量</span>
          <span class="pacing__value">{{ stats?.sampleSize ?? 0 }}</span>
        </div>
        <div class="pacing__item">
          <span class="pacing__label">接通率</span>
          <span class="pacing__value">{{ pacingRateText }}</span>
        </div>
        <div class="pacing__item">
          <span class="pacing__label">平均时长</span>
          <span class="pacing__value">{{ pacingTalkText }}</span>
        </div>
        <div class="pacing__item">
          <span class="pacing__label">建议并发</span>
          <span class="pacing__value">{{ pacingPlanText }}</span>
        </div>
      </div>
      <p class="pacing__hint">
        <template v-if="pacingWarmingUp">样本不满 {{ PACING_MIN_SAMPLE }} 通前维持配置并发，攒够后由调度器动态调整。</template>
        <template v-else>按最近一段接通率动态调整并发，上限 {{ stats?.robotNum ?? '—' }} 路；当前 {{ pacingSourceText }}，未配置时跟随全局 itxinfei-callcenter.outbound.pacing.enabled。</template>
      </p>
    </template>
    <p v-else class="pacing__hint">
      当前按任务配置的固定并发 {{ stats?.robotNum ?? '—' }} 路外呼；预测拨号任务级开关：{{ pacingSourceText }}，也可在任务编辑里切换。
    </p>
  </div>
</template>

<style scoped lang="less">
.stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-md);
}

.stat {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
  padding: var(--xf-gap-md) var(--xf-gap-md);
  border-radius: var(--xf-radius);
  background: var(--xf-bg);
  border: 1px solid var(--xf-border);
}

.stat__label {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.stat__value {
  color: var(--xf-text-1);
  font-size: var(--xf-font-xl);
  font-weight: 600;
  line-height: 1.2;
}

/* 结果分布：与统计卡片同层的条目区，计数之和恒等于已拨打 */
.dist {
  padding: var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius);
  background: var(--xf-bg);
}

.dist__head {
  display: flex;
  align-items: baseline;
  gap: var(--xf-gap-xs);
  margin-bottom: var(--xf-gap);
}

.dist__title {
  color: var(--xf-text-1);
  font-size: var(--xf-font-sm);
  font-weight: 600;
}

.dist__hint {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.dist__items {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--xf-gap);
}

.dist__item {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.dist__label {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dist__value {
  color: var(--xf-text-1);
  font-size: var(--xf-font-lg);
  font-weight: 600;
  line-height: 1.2;
}

.dist__pct {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

/* 预测拨号：与统计卡片同层的一行说明区，未启用时整块弱化，不摆空数据 */
.pacing {
  padding: var(--xf-gap-md);
  margin-bottom: var(--xf-gap-md);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius);
  background: var(--xf-bg);
}

.pacing.is-off {
  background: transparent;
}

.pacing__head {
  display: flex;
  align-items: baseline;
  gap: var(--xf-gap-xs);
  margin-bottom: var(--xf-gap);
}

.pacing__title {
  color: var(--xf-text-1);
  font-size: var(--xf-font-sm);
  font-weight: 600;
}

.pacing__state {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.pacing__items {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--xf-gap);
}

.pacing__item {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.pacing__label {
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
}

.pacing__value {
  color: var(--xf-text-1);
  font-size: var(--xf-font-lg);
  font-weight: 600;
  line-height: 1.2;
}

.pacing__hint {
  margin-top: var(--xf-gap-xs);
  color: var(--xf-text-3);
  font-size: var(--xf-font-xs);
  line-height: 1.6;
}

@media (max-width: 768px) {
  .pacing__items,
  .dist__items {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
