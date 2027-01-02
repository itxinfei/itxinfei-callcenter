<script setup lang="ts">
import type { LineUsageResult } from '@/apis/lineProvider'
import EmptyState from '@/components/EmptyState.vue'

defineProps<{
  usage: LineUsageResult | null
  loading: boolean
}>()

const emit = defineEmits<{
  (e: 'query'): void
}>()

/** 费用后端按分存储，展示统一按元 */
function feeYuan(fen?: number) {
  return `¥${((fen ?? 0) / 100).toFixed(2)}`
}

/** 总时长按可读格式展示，不再直接甩一个秒数 */
function durationText(seconds?: number) {
  const total = seconds ?? 0
  if (total < 60) return `${total} 秒`
  const minutes = Math.floor(total / 60)
  const rest = total % 60
  if (minutes < 60) return rest ? `${minutes} 分 ${rest} 秒` : `${minutes} 分`
  return `${Math.floor(minutes / 60)} 小时 ${minutes % 60} 分`
}
</script>

<template>
  <div class="xf-card xf-card--solid">
    <div class="toolbar toolbar--between">
      <h3 class="block-title">用量 / 话单汇总</h3>
      <el-button size="small" :loading="loading" @click="emit('query')">查询</el-button>
    </div>
    <template v-if="usage">
      <div class="stats-grid">
        <div class="xf-card stat-card">
          <div class="stat-card__label">总呼叫</div>
          <div class="stat-card__value">{{ usage.totalCalls ?? 0 }}<span>通</span></div>
          <div class="stat-card__foot">接通 {{ usage.connectedCalls ?? 0 }} 通</div>
        </div>
        <div class="xf-card stat-card">
          <div class="stat-card__label">总时长</div>
          <div class="stat-card__value stat-card__value--text">{{ durationText(usage.totalDurationSeconds) }}</div>
        </div>
        <div class="xf-card stat-card">
          <div class="stat-card__label">费用</div>
          <div class="stat-card__value">{{ feeYuan(usage.totalFeeFen) }}</div>
          <div class="stat-card__foot">{{ usage.currency || 'CNY' }}</div>
        </div>
        <div class="xf-card stat-card">
          <div class="stat-card__label">数据来源</div>
          <div class="stat-card__value stat-card__value--text">{{ usage.simulated ? '模拟' : '真实' }}</div>
          <div class="stat-card__foot">{{ usage.message || '—' }}</div>
        </div>
      </div>
    </template>
    <EmptyState
      v-else
      compact
      description="还没有取过用量：按当前供应商汇总一次话单（干跑，不产生真实计费）"
    >
      <template #action>
        <el-button type="primary" size="small" :loading="loading" @click="emit('query')">查询用量</el-button>
      </template>
    </EmptyState>
  </div>
</template>

<style scoped lang="less">
@import './line-provider-shared.less';

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--xf-gap-md);
}

@media (max-width: 900px) {
  .stats-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: var(--xf-gap);
  }
}

.stat-card {
  padding: var(--xf-gap-md);
}

.stat-card__label {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.stat-card__value {
  margin: var(--xf-gap-xs) 0 var(--xf-gap-2xs);
  font-size: var(--xf-font-xl);
  font-weight: 600;
  line-height: 1.2;

  span {
    margin-left: var(--xf-gap-2xs);
    font-size: var(--xf-font-sm);
    font-weight: 400;
    color: var(--xf-text-2);
  }

  /* 时长/来源这类文字值不用数字字号，否则会挤成两行 */
  &--text {
    font-size: var(--xf-font-lg);
  }
}

.stat-card__foot {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
}
</style>
