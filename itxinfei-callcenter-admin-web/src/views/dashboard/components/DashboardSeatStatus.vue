<script setup lang="ts">
import BarMeter from '@/components/BarMeter.vue'
import EmptyState from '@/components/EmptyState.vue'

/**
 * 第一屏右卡：坐席五态（空闲 / 通话中 / 小休 / 话后处理 / 离线）横条。
 */
defineProps<{
  rows: Array<{ key: string; label: string; value: number; share: string; tone: 'success' | 'primary' | 'warn' | 'warn-soft' | 'muted' }>
  total: number
  online: number
  monitorOk: boolean
  scopeWord: string
}>()
</script>

<template>
  <section class="xf-card tile">
    <div class="card__head">
      <h3 class="card__title">坐席状态</h3>
      <span class="card__meta">
        {{ monitorOk ? `${scopeWord} · 在线 ${online} / ${total}` : '实时状态未取到' }}
      </span>
    </div>

    <div v-if="monitorOk" class="seats">
      <div v-for="row in rows" :key="row.key" class="seat">
        <span class="seat__label">{{ row.label }}</span>
        <BarMeter :value="row.value" :max="total" :tone="row.tone" />
        <span class="seat__value">
          {{ row.value }}
          <em>{{ row.share }}</em>
        </span>
      </div>
    </div>
    <EmptyState v-else class="tile__empty" compact description="实时坐席状态暂时取不到，稍后自动重试" />
  </section>
</template>

<style scoped lang="less">
@import './dashboard-card.less';

.seats {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: space-between;
  gap: var(--xf-gap);
  margin-top: var(--xf-gap);
  min-width: 0;
}

.seat {
  display: grid;
  grid-template-columns: 64px minmax(0, 1fr) 64px;
  align-items: center;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.seat__label {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-2);
}

.seat__value {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-1);
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.seat__value em {
  margin-left: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  font-style: normal;
  color: var(--xf-text-3);
}
</style>
