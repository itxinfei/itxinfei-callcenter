<script setup lang="ts">
import { computed } from 'vue'
import type { CdrStats } from '@/apis/cdr'
import { formatSeconds } from './cdr-format'

const props = defineProps<{
  stats: CdrStats | null
  statsDate: string
}>()

const emit = defineEmits<{
  'update:statsDate': [value: string]
  /** 统计日期变化后由父页重新拉取概览 */
  change: []
}>()

const dateText = computed({
  get: () => props.statsDate,
  set: (value: string) => emit('update:statsDate', value)
})

/**
 * el-date-picker 的 change 可能早于 update:modelValue，
 * 这里先把日期同步给父页再通知查询，保证 fetchStats 读到的是新日期。
 */
function onChange(value?: string) {
  emit('update:statsDate', value ?? props.statsDate)
  emit('change')
}
</script>

<template>
  <div class="stats-head">
    <span class="stats-head__title">通话概览</span>
    <div class="stats-head__right">
      <span class="stats-head__hint">统计日期</span>
      <el-date-picker v-model="dateText" :clearable="false" value-format="YYYY-MM-DD" @change="onChange" />
    </div>
  </div>

  <div class="stats-grid">
    <div class="xf-card stat-card">
      <div class="stat-card__label">通话总量</div>
      <div class="stat-card__value">{{ stats?.totalCalls ?? 0 }}</div>
      <div class="stat-card__foot">
        呼入 {{ stats?.inboundCalls ?? 0 }} · 呼出 {{ stats?.outboundCalls ?? 0 }}
      </div>
    </div>
    <div class="xf-card stat-card">
      <div class="stat-card__label">接通率</div>
      <div class="stat-card__value">{{ (stats?.answerRate ?? 0).toFixed(2) }}<span>%</span></div>
      <div class="stat-card__foot">已接听 {{ stats?.answeredCalls ?? 0 }} 通</div>
    </div>
    <div class="xf-card stat-card">
      <div class="stat-card__label">AI 完成率</div>
      <div class="stat-card__value">{{ (stats?.aiRate ?? 0).toFixed(2) }}<span>%</span></div>
      <div class="stat-card__foot">AI 独立完成 {{ stats?.aiCalls ?? 0 }} 通 · 转人工 {{ stats?.transferCalls ?? 0 }} 通</div>
    </div>
    <div class="xf-card stat-card">
      <div class="stat-card__label">平均通话时长</div>
      <div class="stat-card__value">{{ formatSeconds(stats?.avgDurationSeconds) }}</div>
      <div class="stat-card__foot">按已接听通话计算</div>
    </div>
  </div>
</template>

<style scoped lang="less">
/* 统计口径归 KPI 卡自己，不再混进筛选工具条 */
.stats-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
  margin-bottom: var(--xf-gap-xs);
}

.stats-head__title {
  font-size: var(--xf-font-sm);
  font-weight: 600;
  color: var(--xf-text-1);
}

.stats-head__right {
  display: flex;
  align-items: center;
  gap: var(--xf-gap-xs);
}

.stats-head__hint {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-3);
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-md);
}

.stat-card {
  padding: var(--xf-gap-md) var(--xf-gap-lg);

  &__label {
    font-size: var(--xf-font-sm);
    color: var(--xf-text-3);
  }

  &__value {
    margin-top: var(--xf-gap-xs);
    font-size: var(--xf-font-xl);
    font-weight: 600;
    line-height: 1.2;
    color: var(--xf-text-1);

    span {
      margin-left: var(--xf-gap-hair);
      font-size: var(--xf-font);
      color: var(--xf-text-3);
    }
  }

  &__foot {
    margin-top: var(--xf-gap-xs);
    font-size: var(--xf-font-xs);
    color: var(--xf-text-3);
  }
}

@media (max-width: 1200px) {
  .stats-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
