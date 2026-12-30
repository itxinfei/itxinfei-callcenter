<script setup lang="ts">
import LoginBrandPanel from './components/LoginBrandPanel.vue'
import LoginFormCard from './components/LoginFormCard.vue'
</script>

<template>
  <div class="login">
    <LoginBrandPanel />
    <LoginFormCard />
  </div>
</template>

<style scoped lang="less">
.login {
  display: grid;
  grid-template-columns: 1.12fr 1fr;
  min-height: 100vh;
  min-height: 100dvh;
  background: var(--xf-bg);
}

@media (max-width: 960px) {
  .login {
    grid-template-columns: 1fr;
  }
}
</style>
