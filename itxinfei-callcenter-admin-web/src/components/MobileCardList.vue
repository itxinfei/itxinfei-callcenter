<script setup lang="ts" generic="T">
import EmptyState from '@/components/EmptyState.vue'

withDefaults(
  defineProps<{
    items: T[]
    loading?: boolean
    emptyDescription?: string
  }>(),
  {
    loading: false,
    emptyDescription: '暂无数据'
  }
)

function rowKey(item: T, index: number) {
  if (item && typeof item === 'object') {
    const record = item as Record<string, unknown>
    const key = record.id ?? record.tenantCode
    if (typeof key === 'string' || typeof key === 'number') return key
  }
  return index
}
</script>

<template>
  <div class="mobile-card-list">
    <!-- 只有还没有数据时才转圈：已经有卡片时刷新直接替换，不把内容压暗 -->
    <div class="xf-spin-box"  v-loading="loading && !items.length">
      <div v-if="items.length" class="mobile-card-list__body">
        <article v-for="(item, index) in items" :key="rowKey(item, index)" class="mobile-card">
          <slot name="item" :item="item" :index="index" />
        </article>
      </div>
      <EmptyState v-else :description="emptyDescription">
        <template v-if="$slots['empty-action']" #action>
          <slot name="empty-action" />
        </template>
      </EmptyState>
    </div>
  </div>
</template>

<style scoped lang="less">
.mobile-card-list__body {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap);
}

/* 平板宽度还按手机排一列时，一张卡能拉到 700px 宽、内容稀稀拉拉；
   过了 720 就按两列铺，卡片宽度回到手机尺度，信息密度也回来了 */
@media (min-width: 720px) {
  .mobile-card-list__body {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    align-items: stretch;
    gap: var(--xf-gap);
  }
}

.mobile-card {
  display: flex;
  flex-direction: column;
  padding: var(--xf-gap-md);
  background: var(--xf-surface);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
}
</style>
