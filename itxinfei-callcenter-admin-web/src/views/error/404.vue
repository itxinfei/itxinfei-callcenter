<script setup lang="ts">
import { useRouter } from 'vue-router'
import { brandAsset } from '@/consts/brand'

const router = useRouter()
const notFoundVisual = brandAsset('not-found.png')
</script>

<template>
  <div class="xf-page not-found-page">
    <div class="xf-card xf-card--solid not-found">
      <img class="not-found__visual" :src="notFoundVisual" alt="" aria-hidden="true" />
      <h1 class="not-found__code">404</h1>
      <p class="not-found__desc">页面不存在，可能已被移除或地址有误。</p>
      <el-button type="primary" @click="router.push('/dashboard')">返回工作台</el-button>
    </div>
  </div>
</template>

<style scoped lang="less">
.not-found-page {
  min-height: 100vh;
  justify-content: center;
  padding: var(--xf-gap-lg);
  background: var(--xf-bg);
}

.not-found {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--xf-gap);
  width: min(100%, 640px);
  margin: 0 auto;
  padding: var(--xf-gap-3xl) var(--xf-gap-lg);
}

.not-found__visual {
  width: min(360px, 72vw);
  user-select: none;
}

.not-found__code {
  font-size: var(--xf-font-3xl);
  letter-spacing: 2px;
  color: var(--xf-primary);
}

.not-found__desc {
  color: var(--xf-text-3);
}
</style>
