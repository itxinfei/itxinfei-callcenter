<script setup lang="ts">
import { onMounted, onUnmounted } from 'vue'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import { RouterView } from 'vue-router'
import 'dayjs/locale/zh-cn'
import { enableLinkKeyboardA11y } from '@/composables/useLinkKeyboardA11y'

/** 行内操作链接补齐键盘可达性（Tab 聚焦 + Enter/Space 触发），只作用于 a:not([href]) */
let disposeA11y: (() => void) | undefined
onMounted(() => {
  disposeA11y = enableLinkKeyboardA11y()
})
onUnmounted(() => disposeA11y?.())
</script>

<template>
  <el-config-provider :locale="zhCn">
    <RouterView />
  </el-config-provider>
</template>
