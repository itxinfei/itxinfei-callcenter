<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { brandAsset } from '@/consts/brand'

const route = useRoute()
const title = computed(() => (route.meta.title as string) || '模块')
const emptyVisual = brandAsset('empty-state.png')

const modules = computed(() => (route.meta.pending ? ['页面骨架待接入'] : []))
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid placeholder">
      <img class="placeholder__visual" :src="emptyVisual" alt="" aria-hidden="true" />
      <div class="placeholder__content">
        <h2 class="placeholder__title">{{ title }} · 建设中</h2>
        <p class="placeholder__desc">
          该模块的页面骨架已就位，等待后端接口接入。当前清单见
          <code>docs/02-管理端接口清单.md</code>。
        </p>
        <ul v-if="modules.length" class="placeholder__list">
          <li v-for="item in modules" :key="item">{{ item }}</li>
        </ul>
      </div>
    </div>
  </div>
</template>

<style scoped lang="less">
.placeholder {
  display: grid;
  grid-template-columns: 200px 1fr;
  align-items: center;
  gap: var(--xf-gap-xl);
  width: min(100%, 860px);
  margin: 0 auto;
  padding: var(--xf-gap-2xl) var(--xf-gap-2xl);
}

.placeholder__visual {
  width: 200px;
  max-width: 100%;
  user-select: none;
}

.placeholder__content {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: var(--xf-gap);
}

.placeholder__title {
  font-size: var(--xf-font-lg);
  color: var(--xf-text-1);
}

.placeholder__desc {
  max-width: 560px;
  font-size: var(--xf-font-sm);
  line-height: 1.8;
  color: var(--xf-text-3);
}

.placeholder__list {
  display: flex;
  gap: var(--xf-gap-xs);
  flex-wrap: wrap;

  li {
    padding: var(--xf-gap-2xs) var(--xf-gap);
    border-radius: var(--xf-radius-pill);
    border: 1px solid var(--xf-border);
    font-size: var(--xf-font-xs);
    color: var(--xf-text-2);
  }
}

@media (max-width: 720px) {
  .placeholder {
    grid-template-columns: 1fr;
    justify-items: center;
    padding: var(--xf-gap-xl) var(--xf-gap-lg);
    text-align: center;
  }

  .placeholder__content {
    align-items: center;
  }

  .placeholder__visual {
    width: 160px;
  }
}
</style>
