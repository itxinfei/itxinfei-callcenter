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
          <div class="stat-card__value">{{ usage.totalCalls ?? 0 }}</div>
          <div class="stat-card__foot">接通 {{ usage.connectedCalls ?? 0 }} 通</div>
        </div>
        <div class="xf-card stat-card">
          <div class="stat-card__label">总时长</div>
          <div class="stat-card__value">{{ usage.totalDurationSeconds ?? 0 }}<span>秒</span></div>
        </div>
        <div class="xf-card stat-card">
          <div class="stat-card__label">费用</div>
          <div class="stat-card__value">{{ usage.totalFeeFen ?? 0 }}<span>分</span></div>
          <div class="stat-card__foot">{{ usage.currency || '' }}</div>
        </div>
        <div class="xf-card stat-card">
          <div class="stat-card__label">数据来源</div>
          <div class="stat-card__value">{{ usage.simulated ? '模拟' : '真实' }}</div>
          <div class="stat-card__foot">{{ usage.message || '—' }}</div>
        </div>
      </div>
    </template>
    <EmptyState v-else description="点击「查询」获取用量汇总" />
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
}

.stat-card__foot {
  font-size: var(--xf-font-xs);
  color: var(--xf-text-2);
}
</style>
