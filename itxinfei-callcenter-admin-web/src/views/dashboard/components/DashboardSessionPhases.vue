<script setup lang="ts">
import BarMeter from '@/components/BarMeter.vue'

/**
 * 第二屏左卡：进行中会话按阶段归并（对话中 / 转人工播报 / 转人工中 / 收尾挂机）。
 */
defineProps<{
  groups: Array<{ key: string; label: string; value: number; tone: 'primary' | 'warn' | 'warn-soft' | 'muted' }>
  total: number
  longest: number
  monitorOk: boolean
  formatDuration: (seconds?: number) => string
}>()
</script>

<template>
  <section class="xf-card tile">
    <div class="card__head">
      <h3 class="card__title">会话阶段</h3>
      <RouterLink to="/calling/monitor" class="card__link">实时监控</RouterLink>
    </div>
    <p v-if="total" class="tile__sub">
      当前 {{ total }} 通 AI 会话在进行 · 最长已持续 {{ formatDuration(longest) }}
    </p>
    <div v-if="monitorOk && total" class="phases">
      <div v-for="row in groups" :key="row.key" class="phase">
        <div class="phase__top">
          <span class="phase__label">{{ row.label }}</span>
          <span class="phase__value">{{ row.value }}</span>
        </div>
        <BarMeter :value="row.value" :max="total" :tone="row.tone" />
      </div>
    </div>
    <p v-else class="card__empty">
      {{ monitorOk ? '当前没有进行中的 AI 会话' : '实时会话暂时取不到，稍后自动重试' }}
    </p>
  </section>
</template>

<style scoped lang="less">
@import './dashboard-card.less';

.phases {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: space-between;
  gap: var(--xf-gap);
  margin-top: var(--xf-gap);
  min-width: 0;
}

.phase {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  min-width: 0;
}

.phase__top {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
  min-width: 0;
}

.phase__label {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--xf-font-sm);
  color: var(--xf-text-1);
}

.phase__value {
  flex: none;
  font-size: var(--xf-font-sm);
  font-weight: 600;
  color: var(--xf-text-1);
  font-variant-numeric: tabular-nums;
}
</style>
