<script setup lang="ts">
/**
 * 顶部概览条：六个跨域数字一行读完，点哪块进哪页。
 * 数据由 dashboard 页的 glance 计算属性下发，跳转用 RouterLink，无需 emit。
 */
defineProps<{
  items: Array<{ key: string; label: string; value: string | number; sub: string; to: string }>
  scopeWord: string
}>()
</script>

<template>
  <section class="xf-card glance">
    <RouterLink v-for="item in items" :key="item.key" :to="item.to" class="glance__cell">
      <span class="glance__label">
        {{ item.label }}
        <em v-if="item.key === 'seat'" class="glance__scope">· {{ scopeWord }}</em>
      </span>
      <span class="glance__value">{{ item.value }}</span>
      <span class="glance__sub">{{ item.sub }}</span>
    </RouterLink>
  </section>
</template>

<style scoped lang="less">
/* 原 .xf-page .glance（与页面 .xf-page .xf-card 的 padding 同权重、靠后生效），
   拆组件后补类名抬到 0,3,0，保证 padding: 0 不被父子注入顺序盖掉。 */
.xf-page .xf-card.glance {
  padding: 0;
  overflow: hidden;
}

.glance {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  min-width: 0;
}

.glance__cell {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-hair);
  min-width: 0;
  padding: var(--xf-gap) var(--xf-gap-md);
  color: inherit;
  text-decoration: none;
  transition: background-color 0.15s ease;
}

.glance__cell:hover {
  background: var(--xf-primary-tint);
}

/* 1px 竖线用伪元素画，不占内容盒宽度，六格数值才能真正对齐 */
.glance__cell::after {
  content: '';
  position: absolute;
  top: 0;
  right: 0;
  width: 1px;
  height: 100%;
  background: var(--xf-border);
}

.glance__cell:last-child::after {
  display: none;
}

.glance__label {
  font-size: var(--xf-font-xs);
  line-height: 16px;
  color: var(--xf-text-3);
}

.glance__scope {
  font-style: normal;
  color: var(--xf-text-3);
}

.glance__value {
  font-size: var(--xf-font-xl);
  line-height: 30px;
  font-weight: 600;
  color: var(--xf-text-1);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.glance__sub {
  font-size: var(--xf-font-xs);
  line-height: 16px;
  color: var(--xf-text-2);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

@media (max-width: 1400px) {
  .glance {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .glance__cell:nth-child(3n)::after {
    display: none;
  }
}

@media (max-width: 900px) {
  .glance {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  /* 两列时只有偶数格在行尾；三列规则要还原，否则第 3 格的分隔线会缺 */
  .glance__cell:nth-child(3n)::after {
    display: block;
  }

  .glance__cell:nth-child(2n)::after {
    display: none;
  }

  /* 两列时格子只有 160 出头，口径说明允许折行，不要省略成「内部 …」 */
  .glance__sub {
    white-space: normal;
    overflow: visible;
  }
}
</style>
