<script setup lang="ts">
import { brandAsset } from '@/consts/brand'

withDefaults(
  defineProps<{
    description?: string
    compact?: boolean
  }>(),
  {
    description: '暂无数据',
    compact: false
  }
)

const emptyVisual = brandAsset('empty-state.png')
</script>

<template>
  <div class="xf-empty" :class="{ 'xf-empty--compact': compact }">
    <img v-if="!compact" class="xf-empty__img" :src="emptyVisual" alt="" aria-hidden="true" />
    <p class="xf-empty__text">{{ description }}</p>
    <div v-if="$slots.action" class="xf-empty__action">
      <slot name="action" />
    </div>
  </div>
</template>
