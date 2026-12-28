<script setup lang="ts">
import BarMeter from '@/components/BarMeter.vue'
import EmptyState from '@/components/EmptyState.vue'

/**
 * 第一屏左卡：今日通话构成（三根柱）+ AI 独立完成 / 转人工两条分流。
 * 数据全部来自 dashboard 页，组件只负责画。
 */
defineProps<{
  calls: { total: number; inbound: number; outbound: number; inner: number }
  callsOk: boolean
  bars: Array<{ key: string; label: string; value: number; height: number; share: string }>
  splits: Array<{ key: string; label: string; value: number; max: number; rate: string; base: string; tone: 'primary' | 'warn' }>
  formatCount: (value?: number | null) => string
}>()
</script>

<template>
  <section class="xf-card tile chart">
    <div class="card__head">
      <h3 class="card__title">今日通话构成</h3>
      <span class="card__meta">单位：通 · 共 {{ callsOk ? formatCount(calls.total) : '—' }}</span>
    </div>

    <div v-if="callsOk && calls.total" class="chart__body">
      <div
        class="plot"
        role="img"
        :aria-label="`今日通话构成：呼入 ${calls.inbound} 通，呼出 ${calls.outbound} 通，内部通话 ${calls.inner} 通`"
      >
        <div v-for="bar in bars" :key="bar.key" class="bar">
          <span class="bar__value">{{ formatCount(bar.value) }}</span>
          <div class="bar__well">
            <div class="bar__fill" :style="{ height: `${bar.height}%` }" />
          </div>
          <span class="bar__label">
            {{ bar.label }}
            <em class="bar__share">{{ bar.share }}</em>
          </span>
        </div>
      </div>

      <div class="splits">
        <div v-for="item in splits" :key="item.key" class="split">
          <div class="split__top">
            <span class="split__label">{{ item.label }}</span>
            <span class="split__value">{{ formatCount(item.value) }}</span>
          </div>
          <BarMeter :value="item.value" :max="item.max" :tone="item.tone" />
          <div class="split__foot">
            <span>{{ item.base }}</span>
            <span>{{ item.rate }}</span>
          </div>
        </div>
      </div>
    </div>
    <EmptyState v-else class="tile__empty" compact :description="callsOk ? '今天还没有通话' : '通话数据暂时取不到，稍后自动重试'" />
  </section>
</template>

<style scoped lang="less">
@import './dashboard-card.less';

.chart__body {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(0, 1fr);
  flex: 1;
  gap: var(--xf-gap-lg);
  margin-top: var(--xf-gap);
  min-width: 0;
}

.plot {
  display: flex;
  align-items: stretch;
  gap: var(--xf-gap-lg);
  min-width: 0;
}

.bar {
  display: flex;
  flex: 1 1 0;
  flex-direction: column;
  align-items: stretch;
  justify-content: center;
  gap: var(--xf-gap-2xs);
  min-width: 0;
}

.bar__value {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
  text-align: center;
  font-variant-numeric: tabular-nums;
}

.bar__well {
  position: relative;
  display: flex;
  align-items: flex-end;
  justify-content: center;
  height: 108px;
}

/* 基线用伪元素，柱底与轴同一条 1px，不被 padding 推开 */
.bar__well::after {
  content: '';
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  height: 1px;
  background: var(--xf-border);
}

.bar__fill {
  width: 56px;
  max-width: 100%;
  background: var(--xf-primary);
  border-radius: var(--xf-radius-xs) var(--xf-radius-xs) 0 0;
  transition: height 0.2s ease;
}

.bar__label {
  display: flex;
  align-items: baseline;
  justify-content: center;
  gap: var(--xf-gap-2xs);
  font-size: var(--xf-font-sm);
  color: var(--xf-text-1);
  white-space: nowrap;
}

.bar__share {
  font-size: var(--xf-font-xs);
  font-style: normal;
  color: var(--xf-text-3);
}

/* 分流面板与柱图同一张卡，靠 1px 竖线分栏，不再单开卡片 */
.splits {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: var(--xf-gap-md);
  min-width: 0;
  padding-left: var(--xf-gap-lg);
}

.splits::before {
  content: '';
  position: absolute;
  top: 0;
  bottom: 0;
  left: 0;
  width: 1px;
  background: var(--xf-border);
}

.split {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  min-width: 0;
}

.split__top {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.split__label {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.split__value {
  font-size: var(--xf-font-md);
  font-weight: 600;
  color: var(--xf-text-1);
  font-variant-numeric: tabular-nums;
}

.split__foot {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  font-variant-numeric: tabular-nums;
}

@media (max-width: 900px) {
  .chart__body {
    grid-template-columns: minmax(0, 1fr);
  }

  .splits {
    padding-top: var(--xf-gap);
    padding-left: 0;
  }

  .splits::before {
    top: 0;
    bottom: auto;
    left: 0;
    width: 100%;
    height: 1px;
  }
}
</style>
