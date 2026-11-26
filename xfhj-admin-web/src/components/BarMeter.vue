<script setup lang="ts">
import { computed } from 'vue'

/**
 * 单条水平比例尺：看板里所有「占比 / 水位」统一用它，
 * 数值本身由外层文字承担，图形只做对比，不重复读数。
 */
const props = withDefaults(
  defineProps<{
    value: number
    /** 分母；≤0 时按 0% 画，不伪造满格 */
    max: number
    tone?: 'primary' | 'success' | 'warn' | 'warn-soft' | 'muted'
  }>(),
  { tone: 'primary' }
)

const percent = computed(() => {
  if (!Number.isFinite(props.value) || !Number.isFinite(props.max) || props.max <= 0) return 0
  return Math.min(100, Math.max(0, (props.value / props.max) * 100))
})
</script>

<template>
  <div class="xf-meter" :class="`is-${tone}`" role="presentation">
    <span class="xf-meter__fill" :style="{ width: `${percent}%` }" />
  </div>
</template>

<style scoped lang="less">
.xf-meter {
  width: 100%;
  height: 8px;
  border-radius: var(--xf-radius-xs);
  background: var(--xf-border);
  overflow: hidden;
}

.xf-meter__fill {
  display: block;
  height: 100%;
  border-radius: var(--xf-radius-xs);
  background: var(--meter-fill);
  transition: width 0.2s ease;
}

.is-primary {
  --meter-fill: var(--xf-primary);
}

.is-success {
  --meter-fill: var(--xf-success);
}

.is-warn {
  --meter-fill: var(--xf-warn);
}

/* 同一语义色的浅一档，用于「小休 / 话后处理」这类需要区分的相邻状态 */
.is-warn-soft {
  --meter-fill: color-mix(in srgb, var(--xf-warn) 70%, var(--xf-surface));
}

.is-muted {
  --meter-fill: var(--xf-text-3);
}
</style>
