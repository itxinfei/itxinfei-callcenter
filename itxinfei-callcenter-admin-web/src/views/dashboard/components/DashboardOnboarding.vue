<script setup lang="ts">
import { Check } from '@element-plus/icons-vue'

/**
 * 开通清单：六步进度条。数据与「是否显示」仍由 dashboard 页计算，
 * 跳转（router.push）与「收起」通过 emit 交回页面，路由逻辑不下沉。
 */
defineProps<{
  visible: boolean
  steps: Array<{ key: string; label: string; done: boolean; started: boolean; why: string; to: string; action: string }>
  doneCount: number
  total: number
  currentKey?: string
  currentWhy?: string
  currentAction?: string
  done: boolean
}>()

const emit = defineEmits<{
  collapse: []
  go: []
}>()
</script>

<template>
  <Transition name="onboarding-fade">
    <section v-if="visible" class="xf-card onboarding">
      <div class="onboarding__lead">
        <span class="onboarding__title">开通进度 <b>{{ doneCount }}/{{ total }}</b></span>
        <span class="onboarding__why">{{ currentWhy }}</span>
      </div>
      <div class="onboarding__steps">
        <el-tooltip v-for="(step, index) in steps" :key="step.key" :content="step.why">
          <RouterLink
            :to="step.to"
            class="onboarding__step"
            :class="{
              'is-done': step.done,
              'is-current': step.key === currentKey && !step.done,
              'is-started': step.started && !step.done
            }"
          >
            <span class="onboarding__dot">
              <Check v-if="step.done" />
              <template v-else>{{ index + 1 }}</template>
            </span>
            <span class="onboarding__label">{{ step.label }}</span>
          </RouterLink>
        </el-tooltip>
      </div>
      <el-button v-if="!done" type="primary" size="small" @click="emit('go')">
        {{ currentAction }}
      </el-button>
      <el-button v-else type="text" size="small" @click="emit('collapse')">收起</el-button>
    </section>
  </Transition>
</template>

<style scoped lang="less">
.onboarding-fade-enter-active,
.onboarding-fade-leave-active {
  transition: opacity 0.2s ease, transform 0.2s ease;
}

.onboarding-fade-enter-from,
.onboarding-fade-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

/* 原选择器是 .xf-page .onboarding（与页面 .xf-page .xf-card 的 padding 同权重、靠后生效）。
   拆组件后补一个类名把权重抬到 0,3,0，避免父子样式注入顺序导致 padding 被盖回 16。 */
.xf-page .xf-card.onboarding {
  display: flex;
  align-items: center;
  gap: var(--xf-gap);
  min-height: 56px;
  padding: 0 var(--xf-gap-md);
  overflow: hidden;
}

.onboarding__lead {
  display: flex;
  flex: none;
  flex-direction: column;
  justify-content: center;
  gap: var(--xf-gap-hair);
  width: 208px;
  min-width: 0;
}

.onboarding__title {
  font-size: var(--xf-font-sm);
  color: var(--xf-text-1);
  white-space: nowrap;
}

.onboarding__title b {
  margin-left: var(--xf-gap-2xs);
  font-weight: 600;
  color: var(--xf-primary);
  font-variant-numeric: tabular-nums;
}

.onboarding__why {
  min-width: 0;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.onboarding__steps {
  display: flex;
  flex: 1 1 0;
  gap: var(--xf-gap-xs);
  min-width: 0;
  padding: var(--xf-gap-xs) 0;
  overflow-x: auto;
  scrollbar-width: none;
}

.onboarding__steps::-webkit-scrollbar {
  display: none;
}

.onboarding__step {
  display: flex;
  flex: none;
  align-items: center;
  gap: var(--xf-gap-xs);
  height: 32px;
  padding: 0 var(--xf-gap-xs);
  color: var(--xf-text-2);
  text-decoration: none;
  border: 1px solid transparent;
  border-radius: var(--xf-radius-sm);
  transition: background-color 0.15s ease, border-color 0.15s ease;
}

.onboarding__step:hover {
  background: var(--xf-bg);
  border-color: var(--xf-border);
}

.onboarding__step.is-current {
  background: var(--xf-primary-tint);
  border-color: var(--xf-primary);
  color: var(--xf-primary);
}

.onboarding__step.is-done {
  color: var(--xf-success);
}

.onboarding__dot {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  font-size: var(--xf-font-xs);
  color: var(--xf-text-3);
  background: var(--xf-bg);
  border-radius: 50%;
  font-variant-numeric: tabular-nums;
}

.onboarding__step.is-current .onboarding__dot {
  color: var(--xf-primary);
  background: var(--xf-bg);
}

/* 有数据但没配完：琥珀点表示「进行中」，和蓝色当前步边框区分 */
.onboarding__step.is-started .onboarding__dot {
  color: var(--xf-warn);
  background: var(--xf-warn-tint);
}

.onboarding__step.is-done .onboarding__dot {
  color: var(--xf-success);
  background: var(--xf-success-tint);
}

.onboarding__label {
  font-size: var(--xf-font-xs);
  white-space: nowrap;
}

@media (max-width: 900px) {
  .onboarding__lead {
    width: 148px;
  }

  .onboarding__why {
    display: none;
  }
}
</style>
