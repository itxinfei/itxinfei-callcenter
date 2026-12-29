<script setup lang="ts">
/**
 * 看板说明行：数据缺失提示（warning）+ AI 模型未配置提示。
 * 两段都是纯展示，条件与文案由页面下发，跳转用 RouterLink，无需 emit。
 */
defineProps<{
  warning: string
  aiConfigured: boolean | null
}>()
</script>

<template>
  <p v-if="warning" class="note note--warn">{{ warning }}</p>
  <p v-if="aiConfigured === false" class="note">
    AI 模型未配置，AI 通话与完成率会保持 0
    <RouterLink to="/ivr/model" class="note__link">去配置</RouterLink>
  </p>
</template>

<style scoped lang="less">
/* 原页面 .note / .note--warn / .note__link 三条规则，随两段说明行一起下沉，规则一字未改 */
.note {
  margin: 0;
  font-size: var(--xf-font-xs);
  line-height: 18px;
  color: var(--xf-text-3);
}

.note--warn {
  color: var(--xf-warn);
}

.note__link {
  color: var(--xf-primary);
  text-decoration: none;
}

.note__link:hover {
  color: var(--xf-primary-hover);
}
</style>
