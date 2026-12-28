<script setup lang="ts">
import EmptyState from '@/components/EmptyState.vue'

/**
 * 今日 24 小时通话分布（整宽）：柱内下半截已接听、上半截未接听，柱高按当天峰值归一。
 */
defineProps<{
  rows: Array<{ hour: number; total: number; answered: number; answeredHeight: number; missedHeight: number }>
  peak: { hour: number; total: number }
  callsTotal: number
  callsAnswered: number
  callsOk: boolean
  formatCount: (value?: number | null) => string
}>()
</script>

<template>
  <section class="xf-card tile trend">
    <div class="card__head">
      <h3 class="card__title">今日 24 小时通话分布</h3>
      <span class="card__meta">
        {{ callsOk && callsTotal ? `单位：通 · 峰值 ${peak.hour}:00 共 ${formatCount(peak.total)} 通` : '单位：通' }}
      </span>
    </div>

    <div v-if="callsOk && callsTotal" class="trend__body">
      <div
        class="trend__plot"
        role="img"
        :aria-label="`今日 24 小时通话分布，合计 ${callsTotal} 通、接通 ${callsAnswered} 通，峰值在 ${peak.hour} 点`"
      >
        <div v-for="row in rows" :key="row.hour" class="hbar">
          <span class="hbar__value">{{ row.total ? formatCount(row.total) : '' }}</span>
          <div class="hbar__well">
            <div class="hbar__column" :title="`${row.hour}:00 共 ${row.total} 通，接通 ${row.answered} 通`">
              <div class="hbar__missed" :style="{ height: `${row.missedHeight}%` }" />
              <div class="hbar__answered" :style="{ height: `${row.answeredHeight}%` }" />
            </div>
          </div>
          <span class="hbar__tick" :class="{ 'hbar__tick--on': row.hour % 3 === 0 }">
            {{ row.hour % 3 === 0 ? `${row.hour}` : '' }}
          </span>
        </div>
      </div>

      <div class="trend__legend">
        <span class="legend"><i class="legend__chip legend__chip--answered" />已接听</span>
        <span class="legend"><i class="legend__chip legend__chip--missed" />未接听</span>
        <span class="legend legend--hint">柱高按峰值归一</span>
      </div>
    </div>
    <EmptyState v-else class="tile__empty" compact :description="callsOk ? '今天还没有通话' : '通话数据暂时取不到，稍后自动重试'" />
  </section>
</template>

<style scoped lang="less">
@import './dashboard-card.less';

.trend__body {
  display: flex;
  align-items: flex-end;
  gap: var(--xf-gap-lg);
  margin-top: var(--xf-gap);
  min-width: 0;
}

.trend__plot {
  display: flex;
  flex: 1 1 auto;
  align-items: stretch;
  gap: var(--xf-gap-2xs);
  min-width: 0;
}

/* 一根柱 = 一个小时：上面是数量，中间是两段堆叠，下面是刻度 */
.hbar {
  display: flex;
  flex: 1 1 0;
  flex-direction: column;
  align-items: stretch;
  justify-content: center;
  gap: var(--xf-gap-2xs);
  min-width: 0;
}

.hbar__value {
  height: 16px;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
  text-align: center;
  font-variant-numeric: tabular-nums;
}

.hbar__well {
  position: relative;
  display: flex;
  align-items: flex-end;
  justify-content: center;
  height: 88px;
}

/* 基线用伪元素，和构成图的轴同一套画法 */
.hbar__well::after {
  content: '';
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  height: 1px;
  background: var(--xf-border);
}

.hbar__column {
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  width: 100%;
  height: 100%;
  max-width: 20px;
  min-width: 6px;
}

.hbar__missed {
  background: var(--xf-text-3);
  border-radius: var(--xf-radius-xs) var(--xf-radius-xs) 0 0;
  transition: height 0.2s ease;
}

.hbar__answered {
  background: var(--xf-primary);
  transition: height 0.2s ease;
}

.hbar__tick {
  height: 16px;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  text-align: center;
  font-variant-numeric: tabular-nums;
}

.hbar__tick--on {
  color: var(--xf-text-2);
}

.trend__legend {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  width: 168px;
  min-width: 168px;
  padding-bottom: var(--xf-gap-md);
}

.legend {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
}

.legend__chip {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: var(--xf-radius-xs);
}

.legend__chip--answered {
  background: var(--xf-primary);
}

.legend__chip--missed {
  background: var(--xf-text-3);
}

.legend--hint {
  margin-top: var(--xf-gap-2xs);
  color: var(--xf-text-3);
  line-height: 1.5;
}

@media (max-width: 900px) {
  /* 手机宽：24 根柱平均只剩 10px 出头，图例挪到图下方一行，柱子保持等高不换行 */
  .trend__body {
    flex-direction: column;
    align-items: stretch;
    gap: var(--xf-gap-xs);
  }

  .trend__legend {
    flex-direction: row;
    flex-wrap: wrap;
    align-items: center;
    width: 100%;
    min-width: 0;
    padding-bottom: 0;
  }

  .hbar__well {
    height: 72px;
  }

  .hbar__column {
    max-width: 14px;
  }

  /* 手机宽每根柱只有 13px：隐藏柱顶数字（会互相挤成一片），峰值改由图例行读 */
  .hbar__value {
    display: none;
  }

  /* 卡片头在窄屏允许折行，标题不被「单位/峰值」挤成两行 */
  .trend .card__head {
    flex-wrap: wrap;
  }

  .trend .card__meta {
    white-space: normal;
  }
}
</style>
