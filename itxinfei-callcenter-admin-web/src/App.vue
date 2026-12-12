<script setup lang="ts">
import { h } from 'vue'
import zhCN from 'ant-design-vue/es/locale/zh_CN'
import { RouterView } from 'vue-router'
import EmptyState from '@/components/EmptyState.vue'
import 'dayjs/locale/zh-cn'

const themeConfig = {
  token: {
    colorPrimary: '#2f6bff',
    colorInfo: '#2f6bff',
    colorLink: '#2f6bff',
    borderRadius: 8
  }
}

/** 表格、列表用插画；下拉、级联这类窄容器只保留一行文字，避免撑开浮层 */
function renderEmpty(componentName?: string) {
  if (componentName && ['Select', 'TreeSelect', 'Cascader', 'Transfer'].includes(componentName)) {
    return h(EmptyState, { compact: true })
  }
  return h(EmptyState)
}
</script>

<template>
  <a-config-provider :locale="zhCN" :theme="themeConfig" :render-empty="renderEmpty">
    <RouterView />
  </a-config-provider>
</template>
