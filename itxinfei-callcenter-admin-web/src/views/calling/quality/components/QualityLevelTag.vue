<script setup lang="ts">
import { xfTagType } from '@/consts/status'
import { levelColor, levelLabel } from './quality-shared'

defineProps<{
  level?: number | string
}>()
</script>

<template>
  <el-tag :type="xfTagType(levelColor(level))">{{ levelLabel(level) }}</el-tag>
</template>
