<script setup lang="ts">
import { brandAsset } from '@/consts/brand'

/**
 * 品牌标识：蓝底圆角方块 + 居中白色图形，全站只有这一份实现。
 * 图形固定为方块边长的 6/7（28→24、44→38）：源图自带约 14% 透明边，
 * 按这个比例才在蓝底里视觉居中，也避免各处各写一套尺寸。
 */
withDefaults(defineProps<{ size?: 'sm' | 'lg' }>(), { size: 'sm' })

const src = brandAsset('logo-mark-white.png')
</script>

<template>
  <span class="brand-mark" :class="`is-${size}`" aria-hidden="true">
    <img class="brand-mark__img" :src="src" alt="" />
  </span>
</template>

<style scoped lang="less">
.brand-mark {
  display: grid;
  place-items: center;
  flex: none;
  background: var(--xf-primary);
  line-height: 0;
  overflow: hidden;

  &.is-sm {
    width: 28px;
    height: 28px;
    border-radius: var(--xf-radius-sm);
  }

  &.is-lg {
    width: 44px;
    height: 44px;
    border-radius: var(--xf-radius);
  }

  &__img {
    display: block;
    object-fit: contain;

    .brand-mark.is-sm & {
      width: 24px;
      height: 24px;
    }

    .brand-mark.is-lg & {
      width: 38px;
      height: 38px;
    }
  }
}
</style>
