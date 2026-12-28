<script setup lang="ts">
/**
 * 第二屏右卡：资源配置水位（线路 / 号码 / DID / 技能组 / 外呼任务 / 租户 / 后台用户）。
 */
defineProps<{
  rows: Array<{ key: string; label: string; note: string; value: string; to: string }>
}>()
</script>

<template>
  <section class="xf-card tile">
    <div class="card__head">
      <h3 class="card__title">资源配置</h3>
      <RouterLink to="/calling/trunk" class="card__link">线路配置</RouterLink>
    </div>
    <div class="resources">
      <RouterLink v-for="row in rows" :key="row.key" :to="row.to" class="resource">
        <span class="resource__name">
          {{ row.label }}
          <em class="resource__note">{{ row.note }}</em>
        </span>
        <span class="resource__value">{{ row.value }}</span>
      </RouterLink>
    </div>
  </section>
</template>

<style scoped lang="less">
@import './dashboard-card.less';

.resources {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: space-between;
  margin-top: var(--xf-gap);
  min-width: 0;
}

.resource {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--xf-gap-xs);
  min-width: 0;
  padding: var(--xf-gap-2xs) var(--xf-gap-2xs);
  border-radius: var(--xf-radius-sm);
  color: inherit;
  text-decoration: none;
  transition: background-color 0.15s ease;
}

.resource:hover {
  background: var(--xf-primary-tint);
}

.resource__name {
  display: flex;
  align-items: baseline;
  gap: var(--xf-gap-2xs);
  min-width: 0;
  font-size: var(--xf-font-sm);
  color: var(--xf-text-1);
}

.resource__note {
  font-size: var(--xf-font-xs);
  font-style: normal;
  color: var(--xf-text-3);
}

.resource__value {
  flex: none;
  font-size: var(--xf-font-sm);
  font-weight: 600;
  color: var(--xf-text-1);
  font-variant-numeric: tabular-nums;
}
</style>
