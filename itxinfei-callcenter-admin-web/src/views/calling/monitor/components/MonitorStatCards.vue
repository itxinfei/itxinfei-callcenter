<script setup lang="ts">
defineProps<{
  summaryCards: { label: string; value: number; foot: string }[]
}>()
</script>

<template>
  <div class="stat-grid">
    <div v-for="card in summaryCards" :key="card.label" class="xf-card stat-card">
      <div class="stat-card__label">{{ card.label }}</div>
      <div class="stat-card__value">{{ card.value }}</div>
      <div class="stat-card__foot">{{ card.foot }}</div>
    </div>
  </div>
</template>

<style scoped lang="less">
.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
  gap: var(--xf-gap);
}

.stat-card {
  padding: var(--xf-gap-md);
}

.stat-card__label {
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
}

.stat-card__value {
  margin: var(--xf-gap-xs) 0 var(--xf-gap-hair);
  font-size: var(--xf-font-xl);
  font-weight: 600;
}

.stat-card__foot {
  color: var(--xf-text-2);
  font-size: var(--xf-font-xs);
}
</style>
