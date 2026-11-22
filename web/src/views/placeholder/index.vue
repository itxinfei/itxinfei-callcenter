<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { ToolOutlined } from '@ant-design/icons-vue'

const route = useRoute()
const title = computed(() => (route.meta.title as string) || '模块')

const modules = computed(() => (route.meta.pending ? ['页面骨架待接入'] : []))
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid placeholder">
      <div class="placeholder__icon"><ToolOutlined /></div>
      <h2 class="placeholder__title">{{ title }} · 建设中</h2>
      <p class="placeholder__desc">
        该模块的页面骨架已就位，等待后端接口接入。当前清单见
        <code>docs/requirements/02-管理端接口清单.md</code>。
      </p>
      <ul v-if="modules.length" class="placeholder__list">
        <li v-for="item in modules" :key="item">{{ item }}</li>
      </ul>
    </div>
  </div>
</template>

<style scoped lang="less">
.placeholder {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 12px;
  padding: 48px;
}

.placeholder__icon {
  display: grid;
  place-items: center;
  width: 48px;
  height: 48px;
  border-radius: 12px;
  background: rgba(47, 107, 255, 0.1);
  color: var(--xf-primary);
  font-size: 22px;
}

.placeholder__title {
  font-size: 18px;
  color: var(--xf-text-1);
}

.placeholder__desc {
  max-width: 560px;
  font-size: 13px;
  line-height: 1.8;
  color: var(--xf-text-3);
}

.placeholder__list {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;

  li {
    padding: 4px 10px;
    border-radius: 999px;
    border: 1px solid var(--xf-border);
    font-size: 12px;
    color: var(--xf-text-2);
  }
}
</style>
