<script setup lang="ts">
import BarMeter from '@/components/BarMeter.vue'

/**
 * 第二屏中卡：队列负载，按「可用人最少」排在前面，只画前四个。
 */
defineProps<{
  rows: Array<{ skillId: string | number; queueName: string; showName: string; members: number; available: number }>
  queueCount: number
  paused: number
  rest: number
  monitorOk: boolean
}>()
</script>

<template>
  <section class="xf-card tile">
    <div class="card__head">
      <h3 class="card__title">队列负载</h3>
      <RouterLink to="/calling/skill" class="card__link">技能组</RouterLink>
    </div>
    <p class="tile__sub">
      {{ monitorOk ? `${queueCount} 个队列 · 暂停 ${paused} 人` : '实时数据未取到' }}
    </p>
    <div v-if="monitorOk && rows.length" class="queues">
      <div v-for="row in rows" :key="row.skillId" class="queue">
        <div class="queue__top">
          <span class="queue__name">{{ row.showName || row.queueName }}</span>
          <span class="queue__meta" :class="{ 'is-starved': row.members > 0 && row.available === 0 }">
            可用 {{ row.available }} / {{ row.members }}
          </span>
        </div>
        <BarMeter :value="row.available" :max="row.members" :tone="row.available > 0 ? 'primary' : 'warn'" />
      </div>
    </div>
    <p v-else class="card__empty">{{ monitorOk ? '还没有配置技能组队列' : '队列数据暂时取不到，稍后自动重试' }}</p>
    <RouterLink v-if="rest" to="/calling/skill" class="tile__foot">另 {{ rest }} 个队列</RouterLink>
  </section>
</template>

<style scoped lang="less">
@import './dashboard-card.less';

.queues {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: space-between;
  gap: var(--xf-gap);
  margin-top: var(--xf-gap);
  min-width: 0;
}

.queue {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  min-width: 0;
}

.queue__top {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.queue__name {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--xf-font-sm);
  color: var(--xf-text-1);
}

.queue__meta {
  flex: none;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  font-variant-numeric: tabular-nums;
}

.queue__meta.is-starved {
  color: var(--xf-warn);
}
</style>
