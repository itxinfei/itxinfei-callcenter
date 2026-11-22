<script setup lang="ts">
import { useRouter } from 'vue-router'

const router = useRouter()
</script>

<template>
  <div class="xf-page">
    <div class="xf-card xf-card--solid not-found">
      <h1 class="not-found__code">404</h1>
      <p class="not-found__desc">页面不存在，可能已被移除或地址有误。</p>
      <a-button type="primary" @click="router.push('/dashboard')">返回工作台</a-button>
    </div>
  </div>
</template>

<style scoped lang="less">
.not-found {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 80px 24px;
}

.not-found__code {
  font-size: 56px;
  letter-spacing: 2px;
  color: var(--xf-primary);
}

.not-found__desc {
  color: var(--xf-text-3);
}
</style>
